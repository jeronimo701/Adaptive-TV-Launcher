import java.awt.Font;
import java.io.ByteArrayInputStream;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;
import java.util.HashSet;
import java.util.zip.ZipFile;

class VerifyUbuntuFonts {
    public static void main(String[] args) throws Exception {
        var expected = Map.of(
            "3128df86a31805618436d0ae5651ba4285d0c9de0a39057d025f64ee33bceb64","Regular",
            "3cd952b8b52581e48a8fa95b31c8829c2baa41b635042a69587d57f98092961e","Medium",
            "679b5c1e09cab3156bb8ef529735f9382bf31ca7ac737382ab959297f8d82ad4","Bold");
        var alphabet=new StringBuilder().appendCodePoint(0x0401).appendCodePoint(0x0451);
        for(int cp=0x0410;cp<=0x044f;cp++)alphabet.appendCodePoint(cp);
        String sample=alphabet.toString();
        var actual=new HashSet<String>();
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        try(var apk=new ZipFile(Path.of(args[0]).toFile())){
            for(var entry : apk.stream().filter(e -> e.getName().endsWith(".ttf")).toList()){
                byte[] bytes=apk.getInputStream(entry).readAllBytes();
                String sha=HexFormat.of().formatHex(digest.digest(bytes));
                if(!expected.containsKey(sha))continue;
                Font font=Font.createFont(Font.TRUETYPE_FONT,new ByteArrayInputStream(bytes));
                if(!font.getFamily().startsWith("Ubuntu")||font.canDisplayUpTo(sample)!=-1)
                    throw new AssertionError("Font lacks required glyph coverage: "+entry.getName());
                if(!actual.add(sha))throw new AssertionError("Duplicate bundled Ubuntu font");
                System.out.println("Ubuntu "+expected.get(sha)+": full Russian alphabet, SHA-256 "+sha);
            }
            if(!actual.equals(expected.keySet()))throw new AssertionError("Missing verified Ubuntu font");
            for(String path:new String[]{"assets/fonts/Ubuntu-UFL.txt","assets/fonts/Ubuntu-FONTLOG.txt"}){
                var entry=apk.getEntry(path);
                if(entry==null||entry.getSize()<500)throw new AssertionError("Missing font notice "+path);
            }
        }
    }
}

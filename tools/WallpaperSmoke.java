package app.adaptivetv.launcher;
/** Read-only primary-source smoke test. No Android rendering and no persistent image asset. */
public final class WallpaperSmoke {
    public static void main(String[] args)throws Exception{WallpaperClient client=new WallpaperClient();WallpaperClient.Photo photo=client.photo("bing","");byte[] bytes=client.image(photo);System.out.println("Bing title: "+photo.title);System.out.println("Credit: "+photo.credit);System.out.println("HTTPS image bytes: "+bytes.length);if(bytes.length<1000||bytes.length>8*1024*1024)throw new IllegalStateException("Unexpected image size");}
}

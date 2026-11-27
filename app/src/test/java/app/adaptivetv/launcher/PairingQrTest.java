package app.adaptivetv.launcher;
import org.junit.Test;
import static org.junit.Assert.*;
public class PairingQrTest {
    @Test public void pairingCodeIsOnlyInFragmentAndKeepsLeadingZeros(){String link=PairingQr.link("http://192.168.1.2:8080","0034 0012");assertEquals("http://192.168.1.2:8080/#code=00340012",link);assertNull(java.net.URI.create(link).getQuery());}
    @Test public void generatedQrDecodesToExactLocalPairingLink()throws Exception{String link=PairingQr.link("http://192.168.1.2:8080","1234 5678");com.google.zxing.common.BitMatrix bits=PairingQr.matrix(link);int size=bits.getWidth()*4;byte[] pixels=new byte[size*size];for(int y=0;y<size;y++)for(int x=0;x<size;x++)pixels[y*size+x]=(byte)(bits.get(x/4,y/4)?0:255);com.google.zxing.LuminanceSource source=new com.google.zxing.LuminanceSource(size,size){public byte[] getRow(int y,byte[] row){if(row==null||row.length<size)row=new byte[size];System.arraycopy(pixels,y*size,row,0,size);return row;}public byte[] getMatrix(){return pixels;}};String actual=new com.google.zxing.qrcode.QRCodeReader().decode(new com.google.zxing.BinaryBitmap(new com.google.zxing.common.HybridBinarizer(source))).getText();assertEquals(link,actual);assertFalse(PairingQr.svg(link).contains("<script"));}
    @Test(expected=IllegalArgumentException.class)public void invalidCodeIsRejected(){PairingQr.link("http://192.168.1.2","123");}
}

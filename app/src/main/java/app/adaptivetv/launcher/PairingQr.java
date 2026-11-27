package app.adaptivetv.launcher;
/** Local QR generation. The pairing code is a URL fragment, never an HTTP query parameter. */
final class PairingQr {
    static String link(String base,String pin){java.net.URI uri=java.net.URI.create(base);String code=pin.replace(" ","");if(!"http".equals(uri.getScheme())||uri.getHost()==null||uri.getRawQuery()!=null||uri.getFragment()!=null||!code.matches("[0-9]{8}"))throw new IllegalArgumentException("Invalid pairing address");return base.replaceAll("/+$","")+"/#code="+code;}
    static com.google.zxing.common.BitMatrix matrix(String link)throws com.google.zxing.WriterException{return new com.google.zxing.qrcode.QRCodeWriter().encode(link,com.google.zxing.BarcodeFormat.QR_CODE,1,1,java.util.Map.of(com.google.zxing.EncodeHintType.CHARACTER_SET,"UTF-8",com.google.zxing.EncodeHintType.MARGIN,4,com.google.zxing.EncodeHintType.ERROR_CORRECTION,com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.M));}
    static String svg(String link)throws com.google.zxing.WriterException{com.google.zxing.common.BitMatrix bits=matrix(link);int size=bits.getWidth();StringBuilder svg=new StringBuilder("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 "+size+" "+size+"\" shape-rendering=\"crispEdges\"><rect width=\"100%\" height=\"100%\" fill=\"white\"/><path fill=\"black\" d=\"");for(int y=0;y<size;y++)for(int x=0;x<size;x++)if(bits.get(x,y))svg.append("M").append(x).append(' ').append(y).append("h1v1h-1z");return svg.append("\"/></svg>").toString();}
    private PairingQr(){}
}

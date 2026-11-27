package app.adaptivetv.launcher;
final class QrDrawable extends android.graphics.drawable.Drawable {
    private final com.google.zxing.common.BitMatrix bits;private final android.graphics.Paint paint=new android.graphics.Paint();
    QrDrawable(String link)throws com.google.zxing.WriterException{bits=PairingQr.matrix(link);}
    @Override public void draw(android.graphics.Canvas canvas){android.graphics.Rect bounds=getBounds();paint.setColor(android.graphics.Color.WHITE);canvas.drawRect(bounds,paint);paint.setColor(android.graphics.Color.BLACK);int cell=Math.max(1,Math.min(bounds.width(),bounds.height())/bits.getWidth()),x=bounds.centerX()-bits.getWidth()*cell/2,y=bounds.centerY()-bits.getHeight()*cell/2;for(int row=0;row<bits.getHeight();row++)for(int col=0;col<bits.getWidth();col++)if(bits.get(col,row))canvas.drawRect(x+col*cell,y+row*cell,x+(col+1)*cell,y+(row+1)*cell,paint);}
    @Override public void setAlpha(int alpha){paint.setAlpha(alpha);}@Override public void setColorFilter(android.graphics.ColorFilter filter){}@Override public int getOpacity(){return android.graphics.PixelFormat.OPAQUE;}
}

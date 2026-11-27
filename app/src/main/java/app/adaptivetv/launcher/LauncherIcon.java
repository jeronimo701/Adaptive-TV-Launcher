package app.adaptivetv.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.view.View;

/** Original small vector glyphs. Only their enclosing frame may shimmer. */
final class LauncherIcon extends View {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF frame=new RectF(2,2,46,46);
    private final String name;
    private final ThemePalette theme;
    private final Shader gradient;
    private final Matrix matrix=new Matrix();
    private float phase;
    private android.graphics.Path artwork,detail;
    LauncherIcon(Context context,String name,ThemePalette theme){
        super(context);this.name=name;this.theme=theme;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        String[] entry=CategoryIcons.find(name);if(entry!=null){String[] paths=entry[2].split("\\|");artwork=path(paths[0]);if(paths.length>1)detail=path(paths[1]);}
        gradient=theme.effect.equals("rainbow")?new android.graphics.SweepGradient(24,24,new int[]{0xffff7777,0xffffc566,0xffa9e982,0xff70d9e8,0xffa997f5,0xffef94cb,0xffff7777},null):new LinearGradient(0,0,48,48,new int[]{theme.border,theme.secondary,theme.border},null,Shader.TileMode.MIRROR);
    }
    void phase(float phase){this.phase=phase;invalidate();}
    private static android.graphics.Path path(String data){
        android.graphics.Path path=new android.graphics.Path();java.util.StringTokenizer tokens=new java.util.StringTokenizer(data);
        while(tokens.hasMoreTokens()){String command=tokens.nextToken();switch(command){
            case "M":path.moveTo(number(tokens),number(tokens));break;
            case "L":path.lineTo(number(tokens),number(tokens));break;
            case "Q":path.quadTo(number(tokens),number(tokens),number(tokens),number(tokens));break;
            case "C":path.cubicTo(number(tokens),number(tokens),number(tokens),number(tokens),number(tokens),number(tokens));break;
            case "Z":path.close();break;
            default:throw new IllegalArgumentException("Unknown icon command: "+command);
        }}return path;
    }
    private static float number(java.util.StringTokenizer tokens){return Float.parseFloat(tokens.nextToken());}
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);canvas.save();canvas.scale(getWidth()/48f,getHeight()/48f);
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.6f);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(theme.border);
        if(!theme.effect.equals("solid")){matrix.setRotate(phase*360,24,24);gradient.setLocalMatrix(matrix);paint.setShader(gradient);}
        canvas.drawRoundRect(frame,12,12,paint);paint.setShader(null);
        paint.setStrokeWidth(2.1f);paint.setColor(theme.accent);
        if(artwork!=null){canvas.drawPath(artwork,paint);if(detail!=null){paint.setColor(theme.ink);canvas.drawPath(detail,paint);}canvas.restore();return;}
        switch(name){
            case "cinema":
                canvas.drawRoundRect(12,13,36,35,3,3,paint);for(int y=17;y<=31;y+=7){canvas.drawLine(15,y,17,y,paint);canvas.drawLine(31,y,33,y,paint);}break;
            case "tv":
                canvas.drawRoundRect(11,17,37,34,3,3,paint);canvas.drawLine(18,11,24,16,paint);canvas.drawLine(30,11,24,16,paint);canvas.drawLine(19,38,29,38,paint);break;
            case "players": case "youtube":
                if(name.equals("youtube"))canvas.drawRoundRect(10,15,38,34,6,6,paint);else canvas.drawCircle(24,24,13,paint);
                paint.setColor(theme.ink);android.graphics.Path triangle=new android.graphics.Path();triangle.moveTo(21,18);triangle.lineTo(30,24);triangle.lineTo(21,30);triangle.close();canvas.drawPath(triangle,paint);break;
            case "apps": case "all":
                for(int y=13;y<=27;y+=14)for(int x=13;x<=27;x+=14)canvas.drawRoundRect(x,y,x+8,y+8,2,2,paint);break;
            case "search":canvas.drawCircle(21,21,9,paint);canvas.drawLine(28,28,36,36,paint);break;
            case "new":
                canvas.drawRoundRect(12,15,36,34,3,3,paint);canvas.drawLine(24,19,24,29,paint);canvas.drawLine(19,24,29,24,paint);break;
            case "web":canvas.drawRoundRect(10,13,38,31,3,3,paint);canvas.drawLine(24,32,24,37,paint);canvas.drawLine(18,37,30,37,paint);canvas.drawCircle(24,22,4,paint);break;
            case "home":canvas.drawLine(11,22,24,12,paint);canvas.drawLine(24,12,37,22,paint);canvas.drawLine(15,20,15,36,paint);canvas.drawLine(15,36,33,36,paint);canvas.drawLine(33,36,33,20,paint);break;
            case "theme":canvas.drawCircle(24,24,13,paint);paint.setStyle(Paint.Style.FILL);for(int i=0;i<3;i++)canvas.drawCircle(18+i*6,20+(i%2)*7,2,paint);break;
            case "scenario":canvas.drawLine(15,15,33,24,paint);canvas.drawLine(33,24,15,34,paint);for(int[] point:new int[][]{{15,15},{33,24},{15,34}})canvas.drawCircle(point[0],point[1],4,paint);break;
            default:
                canvas.drawCircle(24,24,9,paint);for(int i=0;i<8;i++){double angle=i*Math.PI/4;canvas.drawLine(24+(float)Math.cos(angle)*12,24+(float)Math.sin(angle)*12,24+(float)Math.cos(angle)*15,24+(float)Math.sin(angle)*15,paint);}paint.setColor(theme.ink);canvas.drawCircle(24,24,3,paint);
        }
        canvas.restore();
    }
}

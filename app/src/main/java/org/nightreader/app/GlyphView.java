package org.nightreader.app;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.View;

/** Consistent, lightweight line icons with full-sized touch targets. */
final class GlyphView extends View {
    enum Icon { BACK,NEXT,SEARCH,MOON,MORE,BOOKMARK,HIGHLIGHT,SETTINGS,PLUS,FILE,FOCUS,CLOSE,CHECK,MINUS,RESET,SPEAKER,EXPORT }
    private final Icon icon; private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int normal,accent; private boolean active;
    GlyphView(Context c,Icon icon,String description,int normal,int accent,Runnable click) {
        super(c); this.icon=icon;this.normal=normal;this.accent=accent;
        setContentDescription(description);setFocusable(true);setClickable(true);
        if(click!=null)setOnClickListener(v->click.run());
        GradientDrawable mask=new GradientDrawable();mask.setColor(Color.WHITE);mask.setCornerRadius(12*c.getResources().getDisplayMetrics().density);
        setBackground(new RippleDrawable(ColorStateList.valueOf(0x22ffffff),null,mask));
    }
    void setActive(boolean active){this.active=active;setSelected(active);invalidate();}
    private void line(Canvas c,float... coords){Path path=new Path();path.moveTo(coords[0],coords[1]);for(int i=2;i<coords.length;i+=2)path.lineTo(coords[i],coords[i+1]);c.drawPath(path,p);}
    private void polygon(Canvas c,float... coords){Path path=new Path();path.moveTo(coords[0],coords[1]);for(int i=2;i<coords.length;i+=2)path.lineTo(coords[i],coords[i+1]);path.close();c.drawPath(path,p);}
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        float size=22*getResources().getDisplayMetrics().density;
        canvas.save();canvas.translate((getWidth()-size)/2,(getHeight()-size)/2);canvas.scale(size/24,size/24);
        p.setColor(active?accent:normal);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.8f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
        switch(icon){
            case BACK:line(canvas,14.5f,5.5f,8,12,14.5f,18.5f);break;
            case NEXT:line(canvas,9.5f,5.5f,16,12,9.5f,18.5f);break;
            case SEARCH:canvas.drawCircle(10.6f,10.6f,5.8f,p);line(canvas,15,15,20,20);break;
            case MOON:{Path moon=new Path();moon.moveTo(19.8f,15.3f);moon.cubicTo(16,17.1f,11.5f,15.1f,9.6f,11.5f);moon.cubicTo(7.9f,8.4f,8.5f,5.1f,10.3f,3.1f);moon.cubicTo(4.7f,3.9f,2.7f,9.9f,4.5f,14.2f);moon.cubicTo(6.5f,19.3f,12.9f,21.6f,17.3f,18.8f);moon.cubicTo(18.3f,18.1f,19.2f,16.8f,19.8f,15.3f);moon.close();canvas.drawPath(moon,p);break;}
            case MORE:p.setStyle(Paint.Style.FILL);for(int x=5;x<=19;x+=7)canvas.drawCircle(x,12,1.35f,p);break;
            case BOOKMARK:if(active)p.setStyle(Paint.Style.FILL);polygon(canvas,6,3.5f,18,3.5f,18,20.5f,12,16.2f,6,20.5f);break;
            case HIGHLIGHT:polygon(canvas,4,19.5f,5.5f,14.3f,15.9f,3.9f,20.1f,8.1f,9.7f,18.5f);line(canvas,13.5f,6.5f,17.5f,10.5f);line(canvas,3.5f,21,13,21);break;
            case SETTINGS:line(canvas,4,6,14,6);line(canvas,18,6,20,6);canvas.drawCircle(16,6,2,p);line(canvas,4,12,6,12);canvas.drawCircle(8,12,2,p);line(canvas,10,12,20,12);line(canvas,4,18,12,18);canvas.drawCircle(14,18,2,p);line(canvas,16,18,20,18);break;
            case PLUS:line(canvas,12,5,12,19);line(canvas,5,12,19,12);break;
            case FILE:polygon(canvas,6,3.5f,14,3.5f,18.5f,8,18.5f,20.5f,6,20.5f);line(canvas,14,3.5f,14,8,18.5f,8);line(canvas,9,13,15.5f,13);line(canvas,9,16.5f,14,16.5f);break;
            case CLOSE:line(canvas,6,6,18,18);line(canvas,18,6,6,18);break;
            case CHECK:line(canvas,5,12,10,17,19,7);break;
            case MINUS:line(canvas,5,12,19,12);break;
            case RESET:canvas.drawArc(4,4,20,20,-95,280,false,p);line(canvas,4,4,4,10,10,10);break;
            case SPEAKER:polygon(canvas,4,9,8,9,13,5,13,19,8,15,4,15);canvas.drawArc(11,7,21,17,-55,110,false,p);break;
            case EXPORT:line(canvas,12,3,12,16);line(canvas,7,8,12,3,17,8);line(canvas,5,14,5,21,19,21,19,14);break;
            case FOCUS:line(canvas,4,10,4,4,10,4);line(canvas,14,4,20,4,20,10);line(canvas,4,14,4,20,10,20);line(canvas,14,20,20,20,20,14);break;
        }
        canvas.restore();
    }
}

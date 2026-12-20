package org.nightreader.app;

import android.content.Context;
import android.graphics.*;
import android.view.*;
import java.util.*;

final class ReaderPage extends View {
    interface Host { void highlight(int page,RectF area); void step(int delta); void zoomChanged(float zoom); void toggleControls(); }
    private final Host host; private final boolean continuous;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final RectF pageRect=new RectF();
    private Bitmap bitmap; int page=-1; float ratio=1.414f,zoom=1,panX,panY;
    boolean fitPage=true,markMode=false;int markColor=0xFFFFD166; int paper=0xFF161616;
    private List<LibraryStore.Mark> marks=Collections.emptyList(); private List<RectF> search=Collections.emptyList();
    private final ScaleGestureDetector pinch; private final GestureDetector gesture;
    private float downX,downY,prevX,prevY;private boolean dragging,scaling; private RectF draft;
    ReaderPage(Context ctx,Host host,boolean continuous){
        super(ctx);this.host=host;this.continuous=continuous;setFocusable(true);setClickable(true);
        pinch=new ScaleGestureDetector(ctx,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            @Override public boolean onScaleBegin(ScaleGestureDetector d){scaling=true;return !ReaderPage.this.continuous&&!markMode;}
            @Override public boolean onScale(ScaleGestureDetector d){setZoom(zoom*d.getScaleFactor());return true;}
        });
        gesture=new GestureDetector(ctx,new GestureDetector.SimpleOnGestureListener(){
            @Override public boolean onDown(MotionEvent e){return true;}
            @Override public boolean onSingleTapConfirmed(MotionEvent e){if(!markMode){performClick();return true;}return false;}
            @Override public boolean onDoubleTap(MotionEvent e){if(!ReaderPage.this.continuous&&!markMode){setZoom(zoom>1.1f?1:2);return true;}return false;}
        });
    }
    void bind(int p,float ratio,List<LibraryStore.Mark> marks,boolean markMode,int markColor,int paper){
        if(page!=p){bitmap=null;search=Collections.emptyList();zoom=1;panX=panY=0;}
        this.page=p;this.ratio=ratio;this.marks=marks;this.markMode=markMode;this.markColor=markColor;this.paper=paper;
        setContentDescription("PDF page "+(p+1)+". Tap to show or hide controls");invalidate();
    }
    void setBitmap(Bitmap b){bitmap=b;invalidate();}
    void displaySearch(List<RectF> a){search=a==null?Collections.emptyList():a;invalidate();}
    void setMarkMode(boolean enabled,int color){markMode=enabled;markColor=color;draft=null;invalidate();}
    void setFit(boolean fit){fitPage=fit;zoom=1;panX=panY=0;invalidate();host.zoomChanged(zoom);}
    void setZoom(float scale){zoom=Math.max(1,Math.min(5,scale));if(zoom==1){panX=panY=0;}invalidate();host.zoomChanged(zoom);}
    private void geometry(){
        float w=getWidth(),h=getHeight();float pad=continuous?0:12*getResources().getDisplayMetrics().density;
        float availableW=Math.max(1,w-2*pad), availableH=Math.max(1,h-2*pad);
        float bw=availableW;
        if(!continuous&&fitPage)bw=Math.min(availableW,availableH/ratio);
        bw*=zoom;float bh=bw*ratio;
        float mx=Math.max(0,(bw-availableW)/2),my=Math.max(0,(bh-availableH)/2);
        panX=Math.max(-mx,Math.min(mx,panX));panY=Math.max(-my,Math.min(my,panY));
        pageRect.set((w-bw)/2+panX,(h-bh)/2+panY,(w+bw)/2+panX,(h+bh)/2+panY);
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);geometry();paint.setColor(paper);c.drawRect(pageRect,paint);
        if(bitmap!=null)c.drawBitmap(bitmap,null,pageRect,paint);
        else{paint.setColor(paper==Color.WHITE?0xFF777777:0xFF8B8796);paint.setTextSize(14*getResources().getDisplayMetrics().scaledDensity);paint.setTextAlign(Paint.Align.CENTER);c.drawText("Rendering page "+(page+1)+"…",pageRect.centerX(),pageRect.centerY(),paint);}
        for(LibraryStore.Mark m:marks)if(m.page==page)drawHighlight(c,m.rect,m.color,105);
        for(RectF rect:search)drawHighlight(c,rect,0xFF9BD8F3,115);
        if(draft!=null)drawHighlight(c,draft,markColor,125);
    }
    private void drawHighlight(Canvas c,RectF a,int color,int alpha){
        paint.setColor(color);paint.setAlpha(alpha);
        c.drawRect(pageRect.left+a.left*pageRect.width(),pageRect.top+a.top*pageRect.height(),pageRect.left+a.right*pageRect.width(),pageRect.top+a.bottom*pageRect.height(),paint);
        paint.setAlpha(255);
    }
    private float nx(float x){return Math.max(0,Math.min(1,(x-pageRect.left)/pageRect.width()));}
    private float ny(float y){return Math.max(0,Math.min(1,(y-pageRect.top)/pageRect.height()));}
    @Override public boolean onTouchEvent(MotionEvent e){
        if(continuous&&!markMode){switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:downX=e.getX();downY=e.getY();dragging=false;return true;
            case MotionEvent.ACTION_MOVE:dragging|=Math.hypot(e.getX()-downX,e.getY()-downY)>ViewConfiguration.get(getContext()).getScaledTouchSlop();return true;
            case MotionEvent.ACTION_UP:if(!dragging)performClick();return true;
            case MotionEvent.ACTION_CANCEL:dragging=true;return true;
            default:return true;
        }}
        if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);
        if(!markMode){pinch.onTouchEvent(e);gesture.onTouchEvent(e);}
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:geometry();downX=prevX=e.getX();downY=prevY=e.getY();scaling=false;dragging=false;draft=null;return true;
            case MotionEvent.ACTION_MOVE:
                if(e.getPointerCount()>1||pinch.isInProgress()){scaling=true;return true;}
                float x=e.getX(),y=e.getY();dragging|=Math.hypot(x-downX,y-downY)>8;
                if(markMode&&pageRect.contains(downX,downY)){draft=new RectF(Math.min(nx(downX),nx(x)),Math.min(ny(downY),ny(y)),Math.max(nx(downX),nx(x)),Math.max(ny(downY),ny(y)));invalidate();}
                else if(!markMode&&!continuous&&!scaling){panX+=x-prevX;panY+=y-prevY;invalidate();}
                prevX=x;prevY=y;return true;
            case MotionEvent.ACTION_UP:
                if(markMode&&draft!=null&&draft.width()>.005f&&draft.height()>.003f){host.highlight(page,draft);}
                else if(!markMode&&!continuous&&!scaling&&Math.abs(e.getX()-downX)>getWidth()*.2f&&Math.abs(e.getX()-downX)>Math.abs(e.getY()-downY)*1.5f&&zoom<=1.01f&&fitPage)host.step(e.getX()<downX?1:-1);
                
                draft=null;invalidate();if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);return true;
            case MotionEvent.ACTION_CANCEL:draft=null;invalidate();return true;
            default:return true;
        }
    }
    @Override public boolean performClick(){super.performClick();if(!markMode)host.toggleControls();return true;}
}

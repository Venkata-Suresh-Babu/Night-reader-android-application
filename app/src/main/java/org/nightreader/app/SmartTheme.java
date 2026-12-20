package org.nightreader.app;

import android.graphics.Bitmap;
import android.graphics.RectF;
import java.util.Arrays;
import java.util.List;

/** Identified images are retained; detected text always takes precedence over image guesses. */
final class SmartTheme {
    enum Mode { ORIGINAL("Original"), SMART("Intelligent"), AMOLED("AMOLED"), INVERT("Invert"), SEPIA("Sepia"), SLATE("Slate");
        final String label; Mode(String label){this.label=label;} }
    static Bitmap apply(Bitmap source, Mode mode, List<RectF> images){return apply(source,mode,images,null);}
    static Bitmap apply(Bitmap source, Mode mode, List<RectF> images,List<RectF> text) {
        if(mode==Mode.ORIGINAL) return source;
        int w=source.getWidth(),h=source.getHeight();
        Bitmap out=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        int[] row=new int[w];boolean[] imageMask=new boolean[w],textMask=new boolean[w];int m=mode.ordinal();
        for(int y=0;y<h;y++){
            source.getPixels(row,0,w,0,y,w,1);
            Arrays.fill(imageMask,false);Arrays.fill(textMask,false);
            if(mode!=Mode.INVERT){
                float ny=(y+.5f)/h;
                fillMask(imageMask,ny,images,0,0);
                fillMask(textMask,ny,text,.0035f,.0025f);
            }
            for(int x=0;x<w;x++)row[x]=ThemeMath.map(row[x],m,imageMask[x],textMask[x]);
            out.setPixels(row,0,w,0,y,w,1);
        }
        source.recycle();
        return out;
    }
    private static void fillMask(boolean[] mask,float ny,List<RectF> boxes,float padX,float padY){
        if(boxes==null)return;int w=mask.length;
        for(RectF a:boxes){
            if(ny>=a.top-padY&&ny<a.bottom+padY){
                int from=Math.max(0,Math.min(w,(int)Math.ceil((a.left-padX)*w-.5f)));
                int to=Math.max(from,Math.min(w,(int)Math.ceil((a.right+padX)*w-.5f)));
                Arrays.fill(mask,from,to,true);
            }
        }
    }
}

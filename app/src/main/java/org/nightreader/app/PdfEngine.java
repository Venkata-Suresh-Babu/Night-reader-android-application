package org.nightreader.app;

import android.graphics.*;
import android.graphics.pdf.PdfRenderer;
import android.graphics.pdf.PdfDocument;
import android.graphics.pdf.content.PdfPageTextContent;
import android.os.ParcelFileDescriptor;
import java.io.*;
import java.util.*;

/** Native Android 15+ engine. No external runtime libraries; no internet or OCR. */
final class PdfEngine implements Closeable {
    final File file;
    final int count;
    final float[] ratios;
    private final int[] widths, heights;
    private final PdfRenderer renderer;
    private final Map<Integer,PageText> texts=new HashMap<>();
    private final Map<Integer,List<RectF>> images=new HashMap<>();

    PdfEngine(File file)throws IOException{
        this.file=file;
        ParcelFileDescriptor fd=ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY);
        PdfRenderer r;
        try {r=new PdfRenderer(fd);}catch(Exception e){fd.close();throw new IOException("Cannot open this PDF",e);}
        renderer=r;
        count=r.getPageCount();
        if(count<1){renderer.close();throw new IOException("This PDF has no pages");}
        ratios=new float[count];widths=new int[count];heights=new int[count];
        try{
            for(int i=0;i<count;i++){
                try(PdfRenderer.Page p=renderer.openPage(i)){
                    widths[i]=Math.max(1,p.getWidth());heights[i]=Math.max(1,p.getHeight());
                    ratios[i]=heights[i]/(float)widths[i];
                }
            }
        }catch(Exception e){renderer.close();throw new IOException("Cannot read page dimensions",e);}
    }
    Bitmap original(int page,int desiredWidth)throws IOException{
        try(PdfRenderer.Page p=renderer.openPage(page)){
            int w=Math.max(1,Math.min(desiredWidth,2800));
            int h=Math.max(1,Math.round(w*(float)p.getHeight()/Math.max(1,p.getWidth())));
            if(h>3600){w=Math.max(1,Math.round(w*3600f/h));h=3600;}
            if((long)w*h>7_000_000){float f=(float)Math.sqrt(7_000_000d/(w*(double)h));w=Math.max(1,(int)(w*f));h=Math.max(1,(int)(h*f));}
            Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
            b.eraseColor(Color.WHITE);p.render(b,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);return b;
        }
    }
    Bitmap render(int page,int width,SmartTheme.Mode mode)throws IOException{
        Bitmap b=original(page,width);
        if(mode==SmartTheme.Mode.ORIGINAL||mode==SmartTheme.Mode.INVERT)return SmartTheme.apply(b,mode,null);
        List<RectF> textBounds=new ArrayList<>();
        try{for(Word word:pageText(page,false).words)textBounds.add(word.box);}catch(Exception ignored){}
        List<RectF> masks=images.get(page);
        if(masks==null){masks=estimateImageTiles(b,textBounds);images.put(page,masks);}
        return SmartTheme.apply(b,mode,masks,textBounds);
    }
    /** Conservative image region estimation. Sparse coloured text never qualifies as an image.
        Text areas are excluded both before and after growing candidate image blocks. */
    static List<RectF> estimateImageTiles(Bitmap input,List<RectF> text){
        int sw=Math.min(400,input.getWidth());
        int sh=Math.max(1,Math.min(650,Math.round(input.getHeight()*sw/(float)input.getWidth())));
        Bitmap thumb=Bitmap.createScaledBitmap(input,sw,sh,true);
        int[] px=new int[sw*sh];thumb.getPixels(px,0,sw,0,0,sw,sh);if(thumb!=input)thumb.recycle();
        int tile=14,cols=(sw+tile-1)/tile,rows=(sh+tile-1)/tile;
        boolean[][] candidate=new boolean[rows][cols],excluded=new boolean[rows][cols],filled=new boolean[rows][cols];
        for(int ty=0;ty<rows;ty++)for(int tx=0;tx<cols;tx++){
            int left=tx*tile,top=ty*tile,right=Math.min(sw,left+tile),bottom=Math.min(sh,top+tile);
            RectF box=new RectF(left/(float)sw,top/(float)sh,right/(float)sw,bottom/(float)sh);
            for(RectF t:text)if(RectF.intersects(t,box)){excluded[ty][tx]=true;break;}
            if(excluded[ty][tx])continue;
            int chromatic=0,ink=0,total=0;float mean=0,square=0;
            for(int y=top;y<bottom;y++)for(int x=left;x<right;x++){
                int c=px[y*sw+x],r=(c>>16)&255,g=(c>>8)&255,b=c&255;
                int max=Math.max(r,Math.max(g,b)),min=Math.min(r,Math.min(g,b));float l=.213f*r+.715f*g+.072f*b;
                if(max-min>32)chromatic++;if(l<224)ink++;mean+=l;square+=l*l;total++;
            }
            if(total==0)continue;
            float c=chromatic/(float)total,inkRatio=ink/(float)total;
            float variance=Math.max(0,square/total-(mean/total)*(mean/total));
            // Dense colour or a varied, dense photo-like gray tile; blue glyphs on white
            // paper do not cover enough area and are no longer mistaken for artwork.
            candidate[ty][tx]=TilePolicy.candidate(excluded[ty][tx],c,inkRatio,variance);
        }
        // Keep contiguous regions with substantial neighbors, never isolated tiles.
        for(int y=0;y<rows;y++)for(int x=0;x<cols;x++){
            if(excluded[y][x])continue;
            int neighbours=0;int horizontal=0,vertical=0;
            for(int dy=-1;dy<=1;dy++)for(int dx=-1;dx<=1;dx++){
                if((dx!=0||dy!=0)&&y+dy>=0&&y+dy<rows&&x+dx>=0&&x+dx<cols&&candidate[y+dy][x+dx]){
                    neighbours++;if(dy==0)horizontal++;if(dx==0)vertical++;
                }
            }
            filled[y][x]=TilePolicy.protect(excluded[y][x],candidate[y][x],neighbours,horizontal,vertical);
        }
        List<RectF> out=new ArrayList<>();
        for(int y=0;y<rows;y++)for(int x=0;x<cols;){
            if(!filled[y][x]){x++;continue;}
            int from=x;while(x<cols&&filled[y][x])x++;
            out.add(new RectF(from*tile/(float)sw,y*tile/(float)sh,Math.min(sw,x*tile)/(float)sw,Math.min(sh,(y+1)*tile)/(float)sh));
        }
        return out;
    }
    static final class Word{
        final String text;final RectF box;
        Word(String text,RectF box){this.text=text;this.box=box;}
    }
    static final class PageText{
        String text="";boolean ocr=false;final List<Word> words=new ArrayList<>();
        List<RectF> locate(String query){
            List<RectF> out=new ArrayList<>();String q=query.toLowerCase(Locale.ROOT);
            for(Word w:words)if(w.text.toLowerCase(Locale.ROOT).contains(q))out.add(w.box);
            return out;
        }
    }
    PageText pageText(int n,boolean unusedScan)throws IOException{
        PageText cached=texts.get(n);if(cached!=null)return cached;
        PageText result=new PageText();StringBuilder text=new StringBuilder();
        try(PdfRenderer.Page page=renderer.openPage(n)){
            float pw=page.getWidth(),ph=page.getHeight();
            for(PdfPageTextContent item:page.getTextContents()){
                String s=item.getText(); if(s==null||s.isEmpty())continue;
                if(text.length()>0)text.append('\n');text.append(s);
                for(RectF box:item.getBounds()){
                    RectF r=new RectF(Math.max(0,box.left/pw),Math.max(0,box.top/ph),Math.min(1,box.right/pw),Math.min(1,box.bottom/ph));
                    if(r.right>r.left&&r.bottom>r.top)result.words.add(new Word(s,r));
                }
            }
        }catch(RuntimeException e){throw new IOException("Text extraction failed",e);}
        result.text=text.toString();texts.put(n,result);return result;
    }
    /** Flattened export only. The source PDF is never overwritten. */
    void export(OutputStream output,List<LibraryStore.Mark> marks,Set<Integer> bookmarks,String op,int page)throws IOException{
        PdfDocument copy=new PdfDocument();int written=0;
        try{
            for(int i=0;i<count;i++){
                if(op.equals("delete")&&i==page||op.equals("extract")&&i!=page)continue;
                boolean rotate=op.equals("rotate")&&i==page;
                int w=widths[i],h=heights[i];
                float scale=Math.min(1,Math.min(1600f/w,2200f/h));w=Math.max(1,Math.round(w*scale));h=Math.max(1,Math.round(h*scale));
                PdfDocument.Page out=copy.startPage(new PdfDocument.PageInfo.Builder(rotate?h:w,rotate?w:h,++written).create());
                Bitmap b=original(i,Math.max(1000,Math.min(1800,w*2)));
                try{
                    Canvas c=out.getCanvas();c.drawColor(Color.WHITE);c.save();
                    if(rotate){c.translate(h,0);c.rotate(90);}
                    Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
                    c.drawBitmap(b,null,new RectF(0,0,w,h),pen);
                    for(LibraryStore.Mark mark:marks)if(mark.page==i){
                        pen.setColor(mark.color);pen.setAlpha(102);
                        c.drawRect(mark.rect.left*w,mark.rect.top*h,mark.rect.right*w,mark.rect.bottom*h,pen);
                    }
                    c.restore();
                }finally{copy.finishPage(out);b.recycle();}
            }
            if(written==0)throw new IOException("Cannot create an empty PDF.");
            copy.writeTo(output);
        }finally{copy.close();}
    }
    @Override public void close(){renderer.close();}
}

package org.nightreader.app;
import android.graphics.*;
import android.graphics.pdf.PdfDocument;
import java.io.*;

/** Original sample PDF, useful for checking colour preservation without importing a file. */
final class DemoPdf {
 static void create(File file)throws IOException{
  PdfDocument doc=new PdfDocument();
  try{
   for(int n=1;n<=3;n++){
    PdfDocument.Page page=doc.startPage(new PdfDocument.PageInfo.Builder(612,792,n).create());
    Canvas c=page.getCanvas();c.drawColor(Color.WHITE);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    p.setColor(0xff6850c7);p.setTextSize(14);p.setTypeface(Typeface.create("sans-serif-medium",0));c.drawText("NIGHT READER  /  FIELD NOTES",50,62,p);
    p.setColor(0xff181821);p.setTextSize(32);p.setTypeface(Typeface.create("serif",Typeface.BOLD));c.drawText(n==1?"Reading after dark":n==2?"Colour in context":"Your reading rhythm",50,125,p);
    p.setTypeface(Typeface.create("sans-serif",0));p.setTextSize(16);
    String[] lines=n==1?new String[]{"A quieter way to read. Intelligent dark mode adapts the paper","and ink while keeping illustrations and coloured diagrams vivid.","Try switching themes, bookmarking a page or drawing a highlight."}:n==2?new String[]{"Colour carries meaning. Compare the chart below with the","original PDF and intelligent reading mode. Coloured data series","stay visible while neutral paper and ink adapt."}:new String[]{"Take the document at your own pace. Switch between","continuous scrolling and horizontal pages. Search for words,","adjust the zoom, or listen using your installed offline voice."};
    for(int i=0;i<lines.length;i++)c.drawText(lines[i],50,170+i*25,p);
    if(n!=2){
     Bitmap b=Bitmap.createBitmap(512,260,Bitmap.Config.ARGB_8888);Canvas a=new Canvas(b);Paint ap=new Paint(Paint.ANTI_ALIAS_FLAG);
     ap.setShader(new LinearGradient(0,0,0,260,new int[]{0xff315a94,0xffe4a98d},null,Shader.TileMode.CLAMP));a.drawRect(0,0,512,260,ap);ap.setShader(null);
     ap.setColor(0xffffd897);a.drawCircle(370,65,38,ap);
     ap.setColor(0xff507c80);Path path=new Path();path.moveTo(0,205);path.lineTo(120,50);path.lineTo(245,210);path.lineTo(340,110);path.lineTo(512,200);path.lineTo(512,260);path.lineTo(0,260);path.close();a.drawPath(path,ap);
     ap.setColor(0xff214956);path.reset();path.moveTo(0,230);path.lineTo(130,150);path.lineTo(250,225);path.lineTo(430,155);path.lineTo(512,230);path.lineTo(512,260);path.lineTo(0,260);path.close();a.drawPath(path,ap);
     c.drawBitmap(b,null,new RectF(50,270,562,530),p);b.recycle();
    }else{
     int[] colors={0xff7460d2,0xff21a68d,0xffea9865};float[] heights={90,170,128};
     for(int i=0;i<3;i++){p.setColor(colors[i]);c.drawRect(100+i*145,490-heights[i],185+i*145,490,p);p.setColor(0xff333333);p.setTextSize(14);c.drawText("Series "+(i+1),100+i*145,520,p);}
     p.setColor(0xff333333);p.setStrokeWidth(1.2f);c.drawLine(65,490,550,490,p);
    }
    p.setColor(0xff181821);p.setTextSize(15);c.drawText("Use the reading toolbar to make this page your own.",50,590,p);
    p.setColor(0xff666666);p.setTextSize(12);c.drawText("Night Reader • original demonstration document",50,744,p);c.drawText(""+n,552,744,p);
    doc.finishPage(page);
   }try(FileOutputStream out=new FileOutputStream(file)){doc.writeTo(out);}
  }finally{doc.close();}
 }
}

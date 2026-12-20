package org.nightreader.app;

/** Pure pixel mapping: protected images remain unchanged; text receives a reliable contrast mapping. */
final class ThemeMath {
    static int map(int c,int mode,boolean image){return map(c,mode,image,false);}
    static int map(int c,int mode,boolean image,boolean text) {
        int r=(c>>16)&255,g=(c>>8)&255,b=c&255;
        if(mode==0)return c;
        if(mode==3)return rgb(255-r,255-g,255-b);
        if(image&&!text)return c;
        int hi=Math.max(r,Math.max(g,b)),lo=Math.min(r,Math.min(g,b));
        float l=.2126f*r+.7152f*g+.0722f*b;
        float strength=1-Math.max(0,Math.min(1,(hi-lo-7)/28f));
        // PDF text, including dark blue links and antialiased text edges, is converted
        // according to luminance rather than exempted by the colour-preservation heuristic.
        if(text)strength=1;
        else if(mode!=4) {
            // Unclassified dark coloured ink must remain legible against the dark paper.
            float darkInk=Math.max(0,Math.min(1,(115-l)/115f));
            float nearPaper=Math.max(0,Math.min(1,(lo-170)/85f));
            strength=Math.max(strength,Math.max(.94f*darkInk,nearPaper));
        }
        if(strength==0)return c;
        int nr,ng,nb;
        if(mode==4){float t=l/255f;nr=Math.round(40+205*t);ng=Math.round(29+198*t);nb=Math.round(18+167*t);}
        else{int paper=mode==2?0:mode==5?57:22,ink=mode==2?255:mode==5?244:236;nr=ng=nb=Math.round(paper+(ink-paper)*(1-l/255f));}
        return rgb(mix(r,nr,strength),mix(g,ng,strength),mix(b,nb,strength));
    }
    private static int rgb(int r,int g,int b){return 0xff000000|(r<<16)|(g<<8)|b;}
    private static int mix(int a,int b,float t){return Math.round(a+(b-a)*t);}
}

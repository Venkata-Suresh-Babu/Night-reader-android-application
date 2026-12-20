package org.nightreader.app;
public final class RenderingTest {
    private static int checks;
    static void check(boolean result,String name){checks++;if(!result)throw new AssertionError(name);}
    static int luminance(int c){return Math.round(.2126f*((c>>16)&255)+.7152f*((c>>8)&255)+.0722f*(c&255));}
    public static void main(String[] args) {
        int blue=0xff0000aa;
        check(ThemeMath.map(0xffabcdef,3,false)==0xff543210,"Invert exact RGB negative");
        check(ThemeMath.map(blue,3,true,true)==0xffffff55,"Invert unchanged even in text and image region");
        check(ThemeMath.map(0xffffffff,5,false,true)==0xff393939,"Slate text-region white paper darkened");
        check(ThemeMath.map(0xffffffff,5,true,true)==0xff393939,"Text takes precedence over a false image region");
        check(luminance(ThemeMath.map(blue,5,false,true))>=220,"Dark blue links become readable");
        check(luminance(ThemeMath.map(blue,5,false,false))>=140,"Unclassified dark blue gets brighter");
        check(ThemeMath.map(0xff000000,1,false,true)==0xffececec,"Smart ink is light");
        check(ThemeMath.map(0xffffffff,2,false,true)==0xff000000,"AMOLED white paper becomes black");
        check(ThemeMath.map(0xff3b92bc,1,true,false)==0xff3b92bc,"Protected RGB image unchanged");
        check(ThemeMath.map(0xffa8a8a8,5,true,false)==0xffa8a8a8,"Protected grayscale image unchanged");
        check(ThemeMath.map(blue,0,true,true)==blue,"Original unchanged");
        check(!TilePolicy.candidate(false,.19f,.24f,2400),"Sparse coloured characters are not image tiles");
        check(!TilePolicy.candidate(true,.90f,.95f,1800),"Text bounds exclude even dense tiles");
        check(TilePolicy.candidate(false,.80f,.83f,800),"Dense chromatic image is identified");
        check(TilePolicy.candidate(false,.0f,.85f,1000),"Dense varied grayscale image is identified");
        check(!TilePolicy.protect(false,true,0,0,0),"Isolated tile is excluded");
        check(!TilePolicy.protect(true,true,8,2,2),"Mask growth never overrides text");
        check(TilePolicy.protect(false,true,5,2,2),"Coherent photo region remains protected");
        System.out.println("PASS: "+checks+" rendering-policy assertions");
    }
}

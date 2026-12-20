package org.nightreader.app;
/** Region classifier separated for deterministic tests. */
final class TilePolicy {
    static boolean candidate(boolean text,float chromatic,float ink,float variance) {
        return !text && ((chromatic>.32f&&ink>.62f)||(ink>.76f&&variance>550));
    }
    static boolean protect(boolean text,boolean candidate,int neighbors,int horizontal,int vertical){
        return !text && ((candidate&&neighbors>=3&&horizontal>0&&vertical>0)||neighbors>=7);
    }
}

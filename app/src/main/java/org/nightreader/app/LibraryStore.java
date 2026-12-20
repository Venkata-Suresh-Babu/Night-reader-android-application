package org.nightreader.app;
import android.content.Context;
import android.graphics.RectF;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class LibraryStore {
    static final class Book {
        String id,name; int page; long used; int total;
        final Set<Integer> bookmarks=new HashSet<>();
        final List<Mark> marks=new ArrayList<>();
        Book(String id,String name){this.id=id;this.name=name;used=System.currentTimeMillis();}
    }
    static final class Mark {
        final int page,color;final RectF rect;
        Mark(int page,RectF rect,int color){this.page=page;this.rect=new RectF(rect);this.color=color;}
    }
    final File dir,index; final List<Book> books=new ArrayList<>();
    LibraryStore(Context c){dir=new File(c.getFilesDir(),"documents");dir.mkdirs();index=new File(c.getFilesDir(),"library.json"); load();}
    File file(Book b){return new File(dir,b.id+".pdf");}
    void load(){
        if(!index.exists())return;
        try{JSONArray js=new JSONArray(new String(java.nio.file.Files.readAllBytes(index.toPath()),StandardCharsets.UTF_8));
            for(int i=0;i<js.length();i++){
                JSONObject j=js.getJSONObject(i);Book b=new Book(j.getString("id"),j.getString("name"));
                if(!file(b).isFile())continue;
                b.page=j.optInt("page");b.total=j.optInt("total");b.used=j.optLong("used");
                JSONArray bm=j.optJSONArray("bookmarks");if(bm!=null)for(int k=0;k<bm.length();k++)b.bookmarks.add(bm.getInt(k));
                JSONArray mm=j.optJSONArray("marks");if(mm!=null)for(int k=0;k<mm.length();k++){JSONObject m=mm.getJSONObject(k);b.marks.add(new Mark(m.getInt("p"),new RectF((float)m.getDouble("l"),(float)m.getDouble("t"),(float)m.getDouble("r"),(float)m.getDouble("b")),m.getInt("c")));}
                books.add(b);
            }
        }catch(Exception e){android.util.Log.e("NightReader","Cannot read library",e);}
    }
    void save(){
        try{
            JSONArray all=new JSONArray();
            for(Book b:books){JSONObject j=new JSONObject();j.put("id",b.id);j.put("name",b.name);j.put("page",b.page);j.put("total",b.total);j.put("used",b.used);
                JSONArray bm=new JSONArray();for(int n:b.bookmarks)bm.put(n);j.put("bookmarks",bm);
                JSONArray mm=new JSONArray();for(Mark m:b.marks){JSONObject o=new JSONObject();o.put("p",m.page);o.put("l",m.rect.left);o.put("t",m.rect.top);o.put("r",m.rect.right);o.put("b",m.rect.bottom);o.put("c",m.color);mm.put(o);}j.put("marks",mm);
                all.put(j);
            }
            File temp=new File(index.getParentFile(),"library.tmp");
            try(FileOutputStream out=new FileOutputStream(temp)){out.write(all.toString().getBytes(StandardCharsets.UTF_8));out.getFD().sync();}
            if(!temp.renameTo(index))throw new IOException("Cannot update library");
        }catch(Exception e){android.util.Log.e("NightReader","Cannot save library",e);}
    }
}

package org.nightreader.app;

import android.app.*;
import android.os.*;
import android.content.*;
import android.content.res.Configuration;
import android.content.res.ColorStateList;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.RippleDrawable;
import android.database.Cursor;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import android.text.*;
import android.view.*;
import android.widget.*;
import android.util.LruCache;

import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

public class MainActivity extends Activity implements ReaderPage.Host {
    private static final int BG=0xff101010,SURFACE=0xff191919,RAISED=0xff252525,INK=0xfff5f5f5,MUTED=0xffa5a5a5,ACCENT=0xffb9b1ff,STROKE=0xff303030;
    private static final int OPEN=42,EXPORT=43;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final LruCache<String,Bitmap> cache=new LruCache<String,Bitmap>(40*1024*1024){
        @Override protected int sizeOf(String key,Bitmap b){return b.getAllocationByteCount();}
    };
    private LibraryStore store; private LibraryStore.Book book; private volatile PdfEngine engine;
    private volatile int generation;private int page=0;
    private boolean continuous=true,fitPage=true,markMode=false,focus=false;
    private int markColor=0xffffd166;private SmartTheme.Mode theme=SmartTheme.Mode.INVERT;
    private LinearLayout root, readerTop,readerBottom;private FrameLayout viewport;
    private TextView title, pageLabel; private GlyphView bookmarkControl,markControl;
    private boolean changingScrub;
    private ListView pages;private ReaderPage single;
    private PageAdapter adapter;private SharedPreferences prefs;
    private String searchTerm="";private final Map<Integer,List<RectF>> searchBoxes=new HashMap<>();
    private String exportOp="annotations";private int exportPage;private TextToSpeech tts;private boolean ttsReady,ttsOffline;

    @Override public void onCreate(Bundle state){
        super.onCreate(state);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        store=new LibraryStore(this);prefs=getSharedPreferences("reader",MODE_PRIVATE);
        try{theme=SmartTheme.Mode.valueOf(prefs.getString("theme","INVERT"));}catch(Exception ignored){}
        continuous=prefs.getBoolean("continuous",true);fitPage=prefs.getBoolean("fitPage",true);
        showHome();
        if(Intent.ACTION_VIEW.equals(getIntent().getAction())&&getIntent().getData()!=null)importPdf(getIntent().getData());
    }
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);if(Intent.ACTION_VIEW.equals(intent.getAction())&&intent.getData()!=null)importPdf(intent.getData());}
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private TextView label(String s,float size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setGravity(Gravity.CENTER_VERTICAL);t.setIncludeFontPadding(false);return t;}
    private TextView heading(String s,float size){TextView t=label(s,size,INK);t.setTypeface(android.graphics.Typeface.create("sans-serif-medium",0));return t;}
    private GradientDrawable shape(int color,float radius,boolean bordered){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));if(bordered)d.setStroke(dp(1),STROKE);return d;}
    private TextView action(String s,Runnable onClick){TextView t=label(s,13,INK);t.setTypeface(Typeface.create("sans-serif-medium",0));t.setGravity(Gravity.CENTER);t.setPadding(dp(13),dp(12),dp(13),dp(12));t.setMinHeight(dp(44));t.setBackground(shape(RAISED,13,false));t.setClickable(true);t.setFocusable(true);t.setOnClickListener(v->onClick.run());return t;}
    private TextView primary(String s,Runnable onClick){TextView t=action(s,onClick);t.setTextColor(0xff211a36);t.setBackground(shape(ACCENT,15,false));return t;}
    private GlyphView glyph(GlyphView.Icon icon,String description,Runnable click){return new GlyphView(this,icon,description,INK,ACCENT,click);}
    private void tool(LinearLayout line,GlyphView control){line.addView(control,new LinearLayout.LayoutParams(dp(48),dp(48)));}
    private void separator(LinearLayout layout){View line=new View(this);line.setBackgroundColor(STROKE);layout.addView(line,new LinearLayout.LayoutParams(-1,dp(1)));}
    private void gap(LinearLayout layout,int height){layout.addView(new View(this),new LinearLayout.LayoutParams(1,dp(height)));}
    private void hgap(LinearLayout layout,int width){layout.addView(new View(this),new LinearLayout.LayoutParams(dp(width),1));}
    private LinearLayout.LayoutParams fill(int height){return new LinearLayout.LayoutParams(-1,height<0?height:dp(height));}
    private void toast(String text){Toast.makeText(this,text,Toast.LENGTH_SHORT).show();}
    private void alert(String title,String text){new AlertDialog.Builder(this).setTitle(title).setMessage(text).setPositiveButton("OK",null).show();}
    private String error(Throwable t){String s=t.getMessage();return s==null?t.getClass().getSimpleName():s;}
    private void attachRoot(){root=column();root.setBackgroundColor(BG);root.setFitsSystemWindows(true);setContentView(root);}
    private void persist(){prefs.edit().putString("theme",theme.name()).putBoolean("continuous",continuous).putBoolean("fitPage",fitPage).apply();if(book!=null){book.page=page;book.used=System.currentTimeMillis();store.save();}}
    private void closeReader(){
        persist();generation++;cache.evictAll();final PdfEngine old=engine;engine=null;book=null;single=null;pages=null;searchBoxes.clear();searchTerm="";markMode=false;focus=false;
        if(old!=null)worker.execute(()->{try{old.close();}catch(Exception ignored){}});
        getWindow().getDecorView().setSystemUiVisibility(0);
    }
    private void showHome(){
        if(book!=null)closeReader();
        attachRoot();
        LinearLayout header=row();header.setPadding(dp(20),0,dp(4),0);
        header.addView(heading("Night Reader",23),new LinearLayout.LayoutParams(0,-2,1));
        tool(header,glyph(GlyphView.Icon.SEARCH,"Search library",()->toggleLibrarySearch()));
        tool(header,glyph(GlyphView.Icon.SETTINGS,"Settings",this::settings));
        root.addView(header,fill(56));
        librarySearch=new EditText(this);librarySearch.setSingleLine();librarySearch.setTextColor(INK);librarySearch.setHintTextColor(MUTED);librarySearch.setHint("Search documents");librarySearch.setTextSize(15);
        librarySearch.setPadding(dp(16),0,dp(16),0);librarySearch.setBackground(shape(SURFACE,8,false));librarySearch.setVisibility(View.GONE);
        LinearLayout.LayoutParams filterParams=fill(44);filterParams.setMargins(dp(20),dp(2),dp(20),dp(8));root.addView(librarySearch,filterParams);
        LinearLayout section=row();section.setPadding(dp(20),0,dp(20),0);
        section.addView(label("Recent documents",14,MUTED),new LinearLayout.LayoutParams(0,-2,1));
        TextView open=label("+  Open PDF",15,ACCENT);open.setGravity(Gravity.CENTER);open.setPadding(dp(10),0,dp(5),0);open.setMinHeight(dp(48));open.setOnClickListener(v->pickFile());open.setFocusable(true);open.setBackground(ripple());
        section.addView(open,new LinearLayout.LayoutParams(-2,dp(48)));root.addView(section,fill(48));
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);LinearLayout list=column();list.setPadding(dp(20),0,dp(20),dp(16));scroll.addView(list);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout cards=column();list.addView(cards,fill(-2));renderLibrary(cards,"");
        librarySearch.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int count){renderLibrary(cards,s.toString());}public void afterTextChanged(Editable e){}});
    }
    private EditText librarySearch;
    private void toggleLibrarySearch(){
        if(librarySearch==null)return;
        android.view.inputmethod.InputMethodManager keyboard=(android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);
        if(librarySearch.getVisibility()==View.VISIBLE){librarySearch.setText("");keyboard.hideSoftInputFromWindow(librarySearch.getWindowToken(),0);librarySearch.setVisibility(View.GONE);}
        else{librarySearch.setVisibility(View.VISIBLE);librarySearch.requestFocus();keyboard.showSoftInput(librarySearch,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);}
    }
    private void renderLibrary(LinearLayout cards,String query){
        cards.removeAllViews();ArrayList<LibraryStore.Book> list=new ArrayList<>(store.books);list.sort((a,b)->Long.compare(b.used,a.used));int found=0;
        for(LibraryStore.Book b:list){
            if(!b.name.toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT)))continue;found++;
            LinearLayout card=row();card.setPadding(dp(2),dp(8),0,dp(8));
            GlyphView fileIcon=glyph(GlyphView.Icon.FILE,"PDF",null);fileIcon.setActive(true);fileIcon.setClickable(false);fileIcon.setFocusable(false);card.addView(fileIcon,new LinearLayout.LayoutParams(dp(34),dp(48)));hgap(card,12);
            LinearLayout detail=column();TextView name=heading(b.name,15);name.setMaxLines(2);name.setEllipsize(TextUtils.TruncateAt.END);detail.addView(name);gap(detail,6);detail.addView(label(b.total>0?"Page "+(b.page+1)+" of "+b.total:"PDF document",12,MUTED));card.addView(detail,new LinearLayout.LayoutParams(0,-2,1));hgap(card,5);
            tool(card,glyph(GlyphView.Icon.MORE,"Document options",()->bookMenu(b)));
            card.setOnClickListener(v->openBook(b));card.setFocusable(true);cards.addView(card,fill(-2));separator(cards);
        }
        if(found==0){TextView empty=label(query.isEmpty()?"No PDFs yet. Open a document to start reading.":"No matching documents.",14,MUTED);empty.setGravity(Gravity.CENTER);empty.setPadding(dp(10),dp(40),dp(10),dp(20));cards.addView(empty,fill(-2));}
    }
    private void bookMenu(LibraryStore.Book b){Sheet s=new Sheet("Document");s.item(GlyphView.Icon.FILE,"Open",null,()->openBook(b));s.item(GlyphView.Icon.FILE,"Rename",null,()->{EditText in=new EditText(this);in.setText(b.name);new AlertDialog.Builder(this).setTitle("Rename document").setView(in).setNegativeButton("Cancel",null).setPositiveButton("Save",(x,y)->{String newName=in.getText().toString().trim();if(!newName.isEmpty()){b.name=newName;store.save();showHome();}}).show();});
        s.item(GlyphView.Icon.CLOSE,"Remove local copy",null,()->new AlertDialog.Builder(this).setTitle("Remove local copy?").setMessage("This removes the imported copy, saved highlights and bookmarks. Your original file is not changed.").setNegativeButton("Cancel",null).setPositiveButton("Remove",(x,y)->{store.file(b).delete();store.books.remove(b);store.save();showHome();}).show());
        s.show();}
    private void pickFile(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("application/pdf");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,OPEN);}
    private void demo(){
        for(LibraryStore.Book b:store.books)if(b.id.equals("demo-v1")){openBook(b);return;}
        LibraryStore.Book b=new LibraryStore.Book("demo-v1","Reading after dark.pdf");try{DemoPdf.create(store.file(b));store.books.add(b);store.save();openBook(b);}catch(Exception e){alert("Demo unavailable",error(e));}
    }
    private String filename(Uri uri){try(Cursor c=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst()){String n=c.getString(0);if(n!=null&&!n.isEmpty())return n;}}catch(Exception ignored){}return "Imported document.pdf";}
    private void importPdf(Uri uri){
        if(book!=null)closeReader();String name=filename(uri);LibraryStore.Book b=new LibraryStore.Book(UUID.randomUUID().toString(),name);
        ProgressDialog working=ProgressDialog.show(this,"Opening PDF","Importing a private local copy…",true,false);
        worker.execute(()->{try(InputStream in=getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(store.file(b))){
            if(in==null)throw new IOException("File is not available");byte[] buffer=new byte[65536];int n;while((n=in.read(buffer))!=-1)out.write(buffer,0,n);
            runOnUiThread(()->{working.dismiss();store.books.add(b);store.save();openBook(b);});
        }catch(Exception e){store.file(b).delete();runOnUiThread(()->{working.dismiss();alert("Could not import PDF",error(e));});}});
    }
    private void openBook(LibraryStore.Book b){
        if(book!=null)closeReader();book=b;page=b.page;int token=++generation;cache.evictAll();
        ProgressDialog loading=ProgressDialog.show(this,"Opening document","Preparing PDF pages…",true,false);
        worker.execute(()->{try{
            PdfEngine opened=new PdfEngine(store.file(b));if(token!=generation){opened.close();return;}engine=opened;
            runOnUiThread(()->{loading.dismiss();if(token!=generation)return;page=Math.max(0,Math.min(b.page,opened.count-1));b.total=opened.count;persist();showReader();});
        }catch(Exception e){runOnUiThread(()->{loading.dismiss();if(token==generation){book=null;showHome();alert("Could not open document",error(e)+"\n\nEncrypted, damaged, or unsupported PDFs may need to be unlocked or repaired first.");}});}});
    }
    private int paper(){switch(theme){case ORIGINAL:return Color.WHITE;case SEPIA:return 0xfff5e3b9;case AMOLED:case INVERT:return Color.BLACK;case SLATE:return 0xff393939;default:return 0xff161616;}}
    private void showReader(){
        if(book==null||engine==null)return;attachRoot();readerTop=column();readerTop.setPadding(dp(2),0,dp(2),0);
        LinearLayout bar=row();tool(bar,glyph(GlyphView.Icon.BACK,"Back to library",this::showHome));
        title=heading(book.name.replaceFirst("(?i)\\.pdf$",""),14);title.setSingleLine(true);title.setEllipsize(TextUtils.TruncateAt.END);bar.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        bookmarkControl=glyph(GlyphView.Icon.BOOKMARK,"Toggle bookmark",this::toggleBookmark);bookmarkControl.setActive(book.bookmarks.contains(page));bookmarkControl.setOnLongClickListener(v->{bookmarkDialog();return true;});tool(bar,bookmarkControl);
        tool(bar,glyph(GlyphView.Icon.MORE,"Reader menu",this::readerMenu));
        readerTop.addView(bar,fill(48));root.addView(readerTop,fill(-2));
        viewport=new FrameLayout(this);viewport.setBackgroundColor(0xff000000);root.addView(viewport,new LinearLayout.LayoutParams(-1,0,1));
        readerBottom=column();readerBottom.setBackgroundColor(BG);
        LinearLayout nav=row();nav.setPadding(dp(12),0,dp(12),0);
        GlyphView prev=glyph(GlyphView.Icon.BACK,"Previous page",()->step(-1));tool(nav,prev);
        pageLabel=label("",13,MUTED);pageLabel.setGravity(Gravity.CENTER);pageLabel.setFocusable(true);pageLabel.setOnClickListener(v->navigationSheet());pageLabel.setBackground(ripple());
        nav.addView(pageLabel,new LinearLayout.LayoutParams(0,dp(48),1));
        tool(nav,glyph(GlyphView.Icon.NEXT,"Next page",()->step(1)));
        markControl=glyph(GlyphView.Icon.HIGHLIGHT,"Finish highlighting",()->{markMode=false;refreshMarks();});markControl.setActive(true);markControl.setVisibility(markMode?View.VISIBLE:View.GONE);tool(nav,markControl);
        readerBottom.addView(nav,fill(48));root.addView(readerBottom,fill(-2));
        buildViewport();updatePage();applyFocus();
    }
    private void buildViewport(){
        viewport.removeAllViews();single=null;pages=null;
        if(continuous){
            pages=new ListView(this);pages.setDivider(null);pages.setDividerHeight(0);pages.setVerticalScrollBarEnabled(false);pages.setClipToPadding(false);pages.setPadding(dp(3),dp(3),dp(3),dp(3));adapter=new PageAdapter();pages.setAdapter(adapter);viewport.addView(pages,new FrameLayout.LayoutParams(-1,-1));pages.setSelection(page);
            pages.setOnScrollListener(new AbsListView.OnScrollListener(){public void onScrollStateChanged(AbsListView v,int state){if(state==SCROLL_STATE_IDLE)persist();}public void onScroll(AbsListView v,int first,int visible,int total){if(total>0&&first!=page&&!changingScrub){page=first;updatePage();}}});
        }else{
            single=new ReaderPage(this,this,false);single.setFit(fitPage);viewport.addView(single,new FrameLayout.LayoutParams(-1,-1));bindSingle();
        }
    }
    private class PageAdapter extends BaseAdapter{
        public int getCount(){return engine==null?0:engine.count;}public Object getItem(int n){return n;}public long getItemId(int n){return n;}
        public View getView(int n,View convert,android.view.ViewGroup parent){
            LinearLayout card;ReaderPage view;
            if(convert==null){card=column();card.setPadding(0,0,0,dp(4));view=new ReaderPage(MainActivity.this,MainActivity.this,true);card.addView(view);}
            else{card=(LinearLayout)convert;view=(ReaderPage)card.getChildAt(0);}
            int w=Math.max(dp(180),getResources().getDisplayMetrics().widthPixels-dp(6));int h=Math.max(1,Math.round(w*engine.ratios[n]));
            view.setLayoutParams(new LinearLayout.LayoutParams(-1,Math.min(h,dp(2600))));view.bind(n,engine.ratios[n],book.marks,markMode,markColor,paper());view.displaySearch(searchBoxes.get(n));requestBitmap(view,n,Math.min(1600,w*2));return card;
        }
    }
    private void bindSingle(){if(single==null||engine==null)return;single.bind(page,engine.ratios[page],book.marks,markMode,markColor,paper());single.displaySearch(searchBoxes.get(page));requestBitmap(single,page,Math.max(1500,Math.min(2600,getResources().getDisplayMetrics().widthPixels*2)));}
    private void requestBitmap(ReaderPage view,int n,int w){
        PdfEngine current=engine;int token=generation;SmartTheme.Mode selected=theme;String key=token+"/"+n+"/"+w+"/"+selected;
        Bitmap saved=cache.get(key);if(saved!=null){view.setBitmap(saved);return;}
        worker.execute(()->{if(token!=generation||engine!=current||selected!=theme)return;
            try{Bitmap b=cache.get(key);if(b==null){b=current.render(n,w,selected);cache.put(key,b);}Bitmap result=b;
                runOnUiThread(()->{if(token==generation&&view.page==n&&selected==theme)view.setBitmap(result);});
            }catch(Exception e){runOnUiThread(()->{if(token==generation&&view.page==n)toast("Page rendering failed: "+error(e));});}
        });
    }
    private void updatePage(){if(engine==null||book==null||pageLabel==null)return;pageLabel.setText((page+1)+"  /  "+engine.count+"   ▾");pageLabel.setContentDescription("Page "+(page+1)+" of "+engine.count+". Open page navigation.");if(bookmarkControl!=null)bookmarkControl.setActive(book.bookmarks.contains(page));}
    private void goPage(int n){if(engine==null)return;page=Math.max(0,Math.min(n,engine.count-1));if(continuous&&pages!=null)pages.setSelection(page);else bindSingle();updatePage();persist();}
    @Override public void step(int delta){goPage(page+delta);}
    private void jumpDialog(){EditText input=new EditText(this);input.setInputType(2);input.setText(""+(page+1));input.selectAll();new AlertDialog.Builder(this).setTitle("Go to page").setMessage("Pages 1–"+engine.count).setView(input).setNegativeButton("Cancel",null).setPositiveButton("Go",(d,n)->{try{int p=Integer.parseInt(input.getText().toString());if(p<1||p>engine.count)toast("Page outside document");else goPage(p-1);}catch(Exception e){toast("Enter a page number");}}).show();}
    private void switchPaged(){continuous=false;showReader();persist();}
    private void zoom(float delta){if(single==null)switchPaged();single.setZoom(single.zoom+delta);}
    @Override public void zoomChanged(float z){}
    private void toggleFocus(){focus=!focus;applyFocus();}
    private void applyFocus(){
        readerTop.setVisibility(focus?View.GONE:View.VISIBLE);
        readerBottom.setVisibility(focus&&!markMode?View.GONE:View.VISIBLE);
        getWindow().getDecorView().setSystemUiVisibility(focus?(View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY):0);
    }
    @Override public void toggleControls(){if(!markMode)toggleFocus();}
    private RippleDrawable ripple(){return new RippleDrawable(ColorStateList.valueOf(0x20ffffff),null,new ColorDrawable(Color.WHITE));}
    private final class Sheet {
        final Dialog dialog; final LinearLayout body;
        Sheet(String title){
            dialog=new Dialog(MainActivity.this);
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
            LinearLayout panel=column();GradientDrawable bg=new GradientDrawable();bg.setColor(SURFACE);float r=dp(22);bg.setCornerRadii(new float[]{r,r,r,r,0,0,0,0});panel.setBackground(bg);
            panel.setPadding(dp(16),dp(10),dp(16),dp(12));
            View handle=new View(MainActivity.this);handle.setBackground(shape(0xff626262,3,false));LinearLayout.LayoutParams handleParams=new LinearLayout.LayoutParams(dp(32),dp(4));handleParams.gravity=Gravity.CENTER_HORIZONTAL;panel.addView(handle,handleParams);
            LinearLayout top=row();top.setPadding(dp(4),dp(5),0,0);top.addView(heading(title,19),new LinearLayout.LayoutParams(0,dp(48),1));tool(top,glyph(GlyphView.Icon.CLOSE,"Close menu",dialog::dismiss));panel.addView(top,fill(-2));
            ScrollView scroll=new ScrollView(MainActivity.this);scroll.setVerticalScrollBarEnabled(false);body=column();scroll.addView(body);
            panel.addView(scroll,new LinearLayout.LayoutParams(-1,-2));
            dialog.setContentView(panel);dialog.setCanceledOnTouchOutside(true);Window w=dialog.getWindow();if(w!=null){w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));w.setGravity(Gravity.BOTTOM);w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);w.setDimAmount(.42f);w.setNavigationBarColor(SURFACE);w.setLayout(-1,-2);}
        }
        void show(){dialog.show();Window w=dialog.getWindow();if(w!=null){w.setLayout(-1,-2);int cap=(int)(getResources().getDisplayMetrics().heightPixels*.85);View decor=w.getDecorView();decor.post(()->{if(dialog.isShowing()&&decor.getHeight()>cap)w.setLayout(-1,cap);});}}
        void item(GlyphView.Icon icon,String text,String value,Runnable click){
            LinearLayout line=row();line.setBackground(ripple());
            GlyphView g=glyph(icon,text,null);g.setClickable(false);g.setFocusable(false);g.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);line.addView(g,new LinearLayout.LayoutParams(dp(40),dp(48)));
            TextView t=label(text,15,INK);line.addView(t,new LinearLayout.LayoutParams(0,dp(48),1));
            if(value!=null&&!value.isEmpty()){TextView v=label(value,12,MUTED);v.setMaxLines(1);v.setEllipsize(TextUtils.TruncateAt.END);v.setPadding(dp(6),0,dp(10),0);line.addView(v,new LinearLayout.LayoutParams(-2,dp(48)));}
            line.setOnClickListener(v->{dialog.dismiss();click.run();});line.setFocusable(true);body.addView(line,fill(48));
        }
        void divider(){gap(body,4);separator(body);gap(body,4);}
        void caption(String text){TextView t=label(text,12,MUTED);t.setPadding(dp(4),0,0,0);body.addView(t,fill(32));}
        void choices(String[] names,int active,java.util.function.IntConsumer click){
            LinearLayout line=row();line.setBackground(shape(BG,10,false));line.setPadding(dp(3),dp(3),dp(3),dp(3));
            for(int i=0;i<names.length;i++){final int n=i;TextView t=label(names[i],13,active==i?INK:MUTED);t.setGravity(Gravity.CENTER);if(active==i)t.setBackground(shape(RAISED,7,false));t.setOnClickListener(v->{dialog.dismiss();click.accept(n);});t.setFocusable(true);t.setSelected(active==i);line.addView(t,new LinearLayout.LayoutParams(0,dp(43),1));}body.addView(line,fill(-2));
        }
    }
    private void navigationSheet(){
        Sheet s=new Sheet("Page navigation");
        TextView value=heading((page+1)+" / "+engine.count,23);value.setGravity(Gravity.CENTER);s.body.addView(value,fill(44));
        SeekBar bar=new SeekBar(this);bar.setMax(Math.max(0,engine.count-1));bar.setProgress(page);bar.setContentDescription("Jump to page");s.body.addView(bar,fill(48));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar b){changingScrub=true;}public void onProgressChanged(SeekBar b,int n,boolean user){if(user)value.setText((n+1)+" / "+engine.count);}public void onStopTrackingTouch(SeekBar b){changingScrub=false;goPage(b.getProgress());}});
        s.item(GlyphView.Icon.FILE,"Enter page number",null,this::jumpDialog);s.item(GlyphView.Icon.BOOKMARK,"Bookmarks",null,this::bookmarkDialog);s.show();
    }
    private void themeDialog(){
        SmartTheme.Mode[] modes={SmartTheme.Mode.INVERT,SmartTheme.Mode.SMART,SmartTheme.Mode.AMOLED,SmartTheme.Mode.SLATE,SmartTheme.Mode.SEPIA,SmartTheme.Mode.ORIGINAL};
        String[] names={"Invert","Intelligent dark","AMOLED","Slate","Sepia","Original"};
        int[] paper={Color.BLACK,0xff161616,Color.BLACK,0xff393939,0xfff5e3b9,Color.WHITE};
        int[] ink={Color.WHITE,0xffeeeeee,0xffeaeaea,0xffe7e7e7,0xff4a3520,Color.BLACK};
        Sheet s=new Sheet("Appearance");
        for(int i=0;i<modes.length;i++){final int n=i;LinearLayout line=row();line.setBackground(ripple());TextView sample=label("Aa",17,ink[i]);sample.setGravity(Gravity.CENTER);sample.setBackground(shape(paper[i],7,true));line.addView(sample,new LinearLayout.LayoutParams(dp(46),dp(36)));hgap(line,12);TextView t=label(names[i],15,INK);line.addView(t,new LinearLayout.LayoutParams(0,dp(48),1));if(theme==modes[i]){GlyphView check=glyph(GlyphView.Icon.CHECK,"Selected",null);check.setActive(true);check.setClickable(false);check.setFocusable(false);line.addView(check,new LinearLayout.LayoutParams(dp(32),dp(44)));}line.setSelected(theme==modes[i]);line.setOnClickListener(v->{s.dialog.dismiss();theme=modes[n];cache.evictAll();persist();if(book!=null)showReader();});line.setFocusable(true);s.body.addView(line,fill(49));}
        s.show();
    }
    private void toggleBookmark(){if(book.bookmarks.contains(page)){book.bookmarks.remove(page);toast("Bookmark removed");}else{book.bookmarks.add(page);toast("Page bookmarked");}persist();updatePage();}
    private void bookmarkDialog(){
        if(book.bookmarks.isEmpty()){alert("Bookmarks","Tap the bookmark icon at the top to bookmark the current page.");return;}
        List<Integer> sorted=new ArrayList<>(book.bookmarks);Collections.sort(sorted);String[] labels=new String[sorted.size()];for(int i=0;i<labels.length;i++)labels[i]="Page "+(sorted.get(i)+1);
        new AlertDialog.Builder(this).setTitle("Bookmarks").setItems(labels,(d,i)->goPage(sorted.get(i))).setNegativeButton("Close",null).show();
    }
    private void highlightDialog(){
        if(markMode){markMode=false;refreshMarks();return;}
        int[] colors={0xffffd166,0xffb7a5ff,0xff81e6b7,0xffff9b87};String[] names={"Yellow","Lavender","Mint","Coral"};
        Sheet s=new Sheet("Highlight colour");LinearLayout palette=row();
        for(int i=0;i<colors.length;i++){final int n=i;LinearLayout cell=column();cell.setGravity(Gravity.CENTER);cell.setPadding(0,dp(8),0,dp(8));View swatch=new View(this);swatch.setBackground(shape(colors[i],24,false));cell.addView(swatch,new LinearLayout.LayoutParams(dp(38),dp(38)));gap(cell,6);TextView name=label(names[i],12,MUTED);name.setGravity(Gravity.CENTER);cell.addView(name,fill(24));cell.setBackground(ripple());cell.setOnClickListener(v->{s.dialog.dismiss();markColor=colors[n];markMode=true;if(focus){focus=false;applyFocus();}refreshMarks();toast("Drag over text to highlight");});cell.setContentDescription(names[i]+" highlight");cell.setFocusable(true);palette.addView(cell,new LinearLayout.LayoutParams(0,-2,1));}s.body.addView(palette,fill(-2));
        s.item(GlyphView.Icon.HIGHLIGHT,"Saved highlights",null,this::marksDialog);s.item(GlyphView.Icon.RESET,"Undo last highlight",null,this::undoHighlight);s.show();
    }
    private void refreshMarks(){if(single!=null)single.setMarkMode(markMode,markColor);if(adapter!=null&&continuous)adapter.notifyDataSetChanged();if(markControl!=null){markControl.setActive(markMode);markControl.setVisibility(markMode?View.VISIBLE:View.GONE);markControl.setContentDescription("Finish highlighting");}if(single!=null)single.invalidate();}
    @Override public void highlight(int p,RectF rect){if(book==null)return;book.marks.add(new LibraryStore.Mark(p,rect,markColor));persist();refreshMarks();toast("Highlight saved locally");}
    private void undoHighlight(){if(book.marks.isEmpty()){toast("No highlights");return;}book.marks.remove(book.marks.size()-1);persist();refreshMarks();toast("Highlight removed");}
    private void marksDialog(){
        if(book.marks.isEmpty()){alert("Highlights","There are no saved highlights.");return;}
        List<LibraryStore.Mark> copied=new ArrayList<>(book.marks);String[] labels=new String[copied.size()];for(int i=0;i<labels.length;i++)labels[i]="Highlight "+(i+1)+" · page "+(copied.get(i).page+1);
        new AlertDialog.Builder(this).setTitle("Saved highlights").setItems(labels,(d,i)->new AlertDialog.Builder(this).setTitle(labels[i]).setItems(new String[]{"Go to page","Remove highlight"},(x,j)->{if(j==0)goPage(copied.get(i).page);else {book.marks.remove(copied.get(i));persist();refreshMarks();}}).show()).setNegativeButton("Close",null).show();
    }
    private void readerMenu(){
        Sheet s=new Sheet("Reading menu");
        s.item(GlyphView.Icon.MOON,"Appearance",theme.label,this::themeDialog);
        s.item(GlyphView.Icon.SETTINGS,"View & zoom",continuous?"Continuous":"Single page",this::viewDialog);
        s.divider();
        s.item(GlyphView.Icon.SEARCH,"Find",null,this::searchDialog);
        s.item(GlyphView.Icon.HIGHLIGHT,markMode?"Finish highlighting":"Highlight",null,this::highlightDialog);
        s.item(GlyphView.Icon.BOOKMARK,"Bookmarks",book.bookmarks.isEmpty()?null:String.valueOf(book.bookmarks.size()),this::bookmarkDialog);
        s.item(GlyphView.Icon.FOCUS,"Full screen",null,this::toggleFocus);
        s.divider();
        s.item(GlyphView.Icon.MORE,"More tools",null,this::additionalTools);
        s.show();
    }
    private void additionalTools(){
        Sheet s=new Sheet("Document tools");
        s.item(GlyphView.Icon.HIGHLIGHT,"Saved highlights",String.valueOf(book.marks.size()),this::marksDialog);
        s.item(GlyphView.Icon.SPEAKER,"Read aloud / extract text",null,this::textDialog);
        s.item(GlyphView.Icon.FILE,"Dictionary & translation",null,()->lookupDialog(""));
        s.item(GlyphView.Icon.EXPORT,"Export PDF copy",null,()->export("annotations"));
        s.item(GlyphView.Icon.FILE,"Organise pages",null,this::organiseDialog);
        if(!searchTerm.isEmpty())s.item(GlyphView.Icon.CLOSE,"Clear search highlights",null,()->{searchBoxes.clear();searchTerm="";showReader();});
        s.show();
    }
    private void viewDialog(){
        Sheet s=new Sheet("View & zoom");
        s.caption("Reading layout");
        s.choices(new String[]{"Vertical scroll","Horizontal swipe"},continuous?0:1,i->{continuous=i==0;persist();showReader();viewDialog();});
        s.caption("Fit");
        s.choices(new String[]{"Page width","Whole page"},!continuous&&fitPage?1:0,i->{if(i==0){fitPage=false;if(single!=null)single.setFit(false);}else{fitPage=true;if(continuous){continuous=false;showReader();}else single.setFit(true);}persist();viewDialog();});
        s.caption("Zoom");
        LinearLayout z=row();TextView percent=heading(single==null?"100%":Math.round(single.zoom*100)+"%",18);percent.setGravity(Gravity.CENTER);
        tool(z,glyph(GlyphView.Icon.MINUS,"Zoom out",()->{zoom(-.25f);percent.setText(Math.round(single.zoom*100)+"%");}));
        z.addView(percent,new LinearLayout.LayoutParams(0,dp(48),1));
        tool(z,glyph(GlyphView.Icon.PLUS,"Zoom in",()->{zoom(.25f);percent.setText(Math.round(single.zoom*100)+"%");}));s.body.addView(z,fill(48));
        s.item(GlyphView.Icon.RESET,"Reset zoom",null,()->{if(single!=null)single.setZoom(1);});
        s.show();
    }
    private void layoutDialog(){new AlertDialog.Builder(this).setTitle("Reading layout").setSingleChoiceItems(new String[]{"Vertical continuous scroll","Horizontal page swipe"},continuous?0:1,(d,i)->{continuous=i==0;persist();if(book!=null)showReader();d.dismiss();}).setNegativeButton("Cancel",null).show();}
    private void searchDialog(){
        LinearLayout box=column();box.setPadding(dp(20),dp(8),dp(20),0);EditText query=new EditText(this);query.setSingleLine(true);query.setHint("Search words or phrases");query.setText(searchTerm);box.addView(query,fill(-2));
        TextView scanNote=new TextView(this);scanNote.setText("Searches selectable PDF text. Scanned pages can be read as images.");box.addView(scanNote,fill(-2));new AlertDialog.Builder(this).setTitle("Find in document").setView(box).setNegativeButton("Cancel",null).setPositiveButton("Find",(d,i)->{String s=query.getText().toString().trim();if(!s.isEmpty())search(s,false);}).show();
    }
    private void search(String query,boolean ocr){
        PdfEngine current=engine;int token=generation;AtomicBoolean cancelled=new AtomicBoolean(false);ProgressDialog progress=new ProgressDialog(this);progress.setTitle("Finding text");progress.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);progress.setMax(current.count);progress.setCancelable(true);progress.setOnCancelListener(d->cancelled.set(true));progress.show();
        worker.execute(()->{ArrayList<Integer> hits=new ArrayList<>();ArrayList<String> previews=new ArrayList<>();Map<Integer,List<RectF>> boxes=new HashMap<>();int skipped=0;
            for(int p=0;p<current.count&&!cancelled.get()&&token==generation;p++){
                try{PdfEngine.PageText text=current.pageText(p,ocr);String lower=text.text.toLowerCase(Locale.ROOT);int at=lower.indexOf(query.toLowerCase(Locale.ROOT));if(at>=0){hits.add(p);String snippet=text.text.substring(Math.max(0,at-35),Math.min(text.text.length(),at+query.length()+55)).replaceAll("\\s+"," ");previews.add("Page "+(p+1)+" · "+snippet);boxes.put(p,text.locate(query));}}
                catch(Exception e){skipped++;}
                final int done=p+1;runOnUiThread(()->progress.setProgress(done));
            }
            int failures=skipped;runOnUiThread(()->{progress.dismiss();if(token!=generation||cancelled.get())return;searchBoxes.clear();searchBoxes.putAll(boxes);searchTerm=query;showReader();
                if(hits.isEmpty())alert("No matches","No matching pages found."+(failures>0?" "+failures+" pages could not be searched.":""));
                else new AlertDialog.Builder(this).setTitle(hits.size()+" matching pages"+(failures>0?" · "+failures+" skipped":"")).setItems(previews.toArray(new String[0]),(d,i)->goPage(hits.get(i))).setNegativeButton("Close",null).show();
            });
        });
    }
    private void textDialog(){
        PdfEngine current=engine;int token=generation,n=page;ProgressDialog loading=ProgressDialog.show(this,"Reading page text","Extracting selectable PDF text…",true,false);
        worker.execute(()->{try{PdfEngine.PageText text=current.pageText(n,true);runOnUiThread(()->{loading.dismiss();if(token!=generation)return;showText(n,text);});}
        catch(Exception e){runOnUiThread(()->{loading.dismiss();if(token==generation)alert("Text unavailable",error(e));});}});
    }
    private void showText(int n,PdfEngine.PageText result){
        if(result.text.trim().isEmpty()){alert("No text found","This page may be a scan or illustration. OCR is not included in the native preview.");return;}
        LinearLayout layout=column();layout.setPadding(dp(16),dp(7),dp(16),dp(10));ScrollView scroll=new ScrollView(this);TextView text=label(result.text,14,INK);text.setTextIsSelectable(true);text.setLineSpacing(dp(3),1);scroll.addView(text);layout.addView(scroll,fill(265));gap(layout,9);
        LinearLayout row=row();row.addView(action("Speak",()->speak(result.text)),new LinearLayout.LayoutParams(0,dp(46),1));hgap(row,5);row.addView(action("Stop",()->{if(tts!=null)tts.stop();}),new LinearLayout.LayoutParams(0,dp(46),1));hgap(row,5);row.addView(action("Copy",()->{((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("PDF text",result.text));toast("Text copied");}),new LinearLayout.LayoutParams(0,dp(46),1));layout.addView(row,fill(-2));gap(layout,9);layout.addView(action("Look up a word",()->lookupDialog("")),fill(46));
        new AlertDialog.Builder(this).setTitle((result.ocr?"OCR":"Extracted text")+" · page "+(n+1)).setView(layout).setPositiveButton("Close",null).show();
    }
    private void speak(String text){
        if(tts==null){
            tts=new TextToSpeech(this,status->{ttsReady=status==TextToSpeech.SUCCESS;if(!ttsReady){toast("No speech engine installed");return;}ttsOffline=false;
                Set<Voice> voices=tts.getVoices();if(voices!=null)for(Voice voice:voices){if(!voice.isNetworkConnectionRequired()&&voice.getLocale().getLanguage().equals("en")&&(voice.getFeatures()==null||!voice.getFeatures().contains("notInstalled"))){ttsOffline=tts.setVoice(voice)==TextToSpeech.SUCCESS;if(ttsOffline)break;}}
                if(ttsOffline)speak(text);else alert("Offline voice unavailable","Install an offline English voice through Android text-to-speech settings. No online voice is used.");
            });return;
        }
        if(!ttsReady){toast("Speech engine is loading");return;}if(!ttsOffline){toast("An offline speech voice is required");return;}tts.stop();
        int max=Math.min(3500,TextToSpeech.getMaxSpeechInputLength());for(int i=0;i<text.length();i+=max)tts.speak(text.substring(i,Math.min(i+max,text.length())),i==0?TextToSpeech.QUEUE_FLUSH:TextToSpeech.QUEUE_ADD,null,"night-"+i);
    }
    private void lookupDialog(String word){
        EditText input=new EditText(this);input.setSingleLine();input.setText(word);input.setHint("English word");new AlertDialog.Builder(this).setTitle("Offline glossary").setMessage("Starter definitions and Hindi / Telugu word equivalents (not sentence translation).").setView(input).setNegativeButton("Cancel",null).setPositiveButton("Look up",(d,i)->alert(input.getText().toString().trim(),OfflineWords.lookup(input.getText().toString()))).show();
    }
    private void organiseDialog(){new AlertDialog.Builder(this).setTitle("Organise pages · flattened export").setItems(new String[]{"Rotate current page 90°","Extract current page","Delete current page in copy"},(d,i)->{if(i==0)export("rotate");if(i==1)export("extract");if(i==2){if(engine.count==1)toast("Cannot delete the only page");else new AlertDialog.Builder(this).setTitle("Delete page "+(page+1)+" in copy?").setNegativeButton("Cancel",null).setPositiveButton("Export copy",(x,y)->export("delete")).show();}}).setNegativeButton("Cancel",null).show();}
    private void export(String op){exportOp=op;exportPage=page;Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("application/pdf");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_TITLE,book.name.replaceFirst("(?i)\\.pdf$","")+"-"+op+".pdf");startActivityForResult(i,EXPORT);}
    @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(result!=RESULT_OK||data==null||data.getData()==null)return;if(req==OPEN)importPdf(data.getData());else if(req==EXPORT&&engine!=null){
        PdfEngine current=engine;String op=exportOp;int n=exportPage;Uri uri=data.getData();List<LibraryStore.Mark> marks=new ArrayList<>(book.marks);Set<Integer> bookmarks=new HashSet<>(book.bookmarks);ProgressDialog loading=ProgressDialog.show(this,"Saving PDF","Writing a flattened independent copy…",true,false);
        worker.execute(()->{try(OutputStream out=getContentResolver().openOutputStream(uri,"w")){if(out==null)throw new IOException("Output location unavailable");current.export(out,marks,bookmarks,op,n);runOnUiThread(()->{loading.dismiss();toast("PDF copy saved");});}catch(Exception e){runOnUiThread(()->{loading.dismiss();alert("Export failed",error(e));});}});
    }}
    private void settings(){
        Sheet s=new Sheet("Settings");
        s.item(GlyphView.Icon.MOON,"Appearance",theme.label,this::themeDialog);
        s.item(GlyphView.Icon.SETTINGS,"Reading layout",continuous?"Vertical":"Horizontal",this::layoutDialog);
        s.divider();
        s.item(GlyphView.Icon.FILE,"Privacy",null,()->alert("Your files stay private","PDFs are copied into app-private storage. No account, ads, internet permission, analytics, or cloud sync. Export requires choosing a destination."));
        s.item(GlyphView.Icon.FILE,"Open demo PDF",null,this::demo);
        s.item(GlyphView.Icon.FILE,"About Night Reader","0.3.1",()->alert("Night Reader · 0.3.1 preview","Android 15+ offline reader. Invert changes all colours; Intelligent mode estimates image areas. OCR is not included. Highlights and bookmarks are saved locally; PDF export is flattened. Speech needs an installed offline voice. Translation is a starter glossary."));
        s.show();
    }
    @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);if(book!=null&&engine!=null)showReader();else showHome();}
    @Override protected void onPause(){super.onPause();persist();}
    @Override public void onBackPressed(){if(focus){toggleFocus();return;}if(book!=null){showHome();return;}super.onBackPressed();}
    @Override protected void onDestroy(){if(tts!=null){tts.stop();tts.shutdown();}if(book!=null)closeReader();worker.shutdown();super.onDestroy();}
}

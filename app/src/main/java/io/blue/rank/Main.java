package io.blue.rank;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.*;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;
import android.view.*;
import android.webkit.*;
import com.kyant.taglib.*;
import java.util.*;
import java.io.*;
import java.util.concurrent.*;
import org.json.*;

public class Main extends Activity {
    static final ExecutorService worker = Executors.newSingleThreadExecutor();
    WebView web;
    SharedPreferences data;
    JSONObject exporting;
    String[] keys={"title","artist","album","genre","year","number","composer","comment"};
    String[] props={"TITLE","ARTIST","ALBUM","GENRE","DATE","TRACKNUMBER","COMPOSER","COMMENT"};

    String tr(String ru,String en){
        return "en".equals(getSharedPreferences("library",0).getString("language","ru"))?en:ru;
    }
    public void onCreate(Bundle b){
        super.onCreate(b);
        data=getSharedPreferences("library",0);
        if(b!=null)try{exporting=new JSONObject(b.getString("export","{}"));}catch(Exception ignored){}
        web=new WebView(this);
        web.setBackgroundColor(0xff02050b);
        android.widget.FrameLayout frame=new android.widget.FrameLayout(this);
        frame.addView(web);
        frame.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());
            return i.consumeSystemWindowInsets();
        });
        getWindow().setStatusBarColor(0xff04132d);
        setContentView(frame);
        navigation(data.getString("theme","dark"));
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(false);
        web.getSettings().setBlockNetworkLoads(true);
        web.setWebViewClient(new WebViewClient(){
            public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){return true;}
        });
        web.addJavascriptInterface(new Bridge(),"Host");
        web.loadUrl("file:///android_asset/index.html");
    }
    void navigation(String theme){
        boolean light="light".equals(theme);
        int color=light?0xffffffff:"gray".equals(theme)?0xff464d59:0xff03060c;
        getWindow().setBackgroundDrawable(new android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0xff041331,color}));
        getWindow().setNavigationBarColor(color);
        View v=getWindow().getDecorView();
        int flag=View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        v.setSystemUiVisibility(light?v.getSystemUiVisibility()|flag:v.getSystemUiVisibility()&~flag);
    }
    protected void onSaveInstanceState(Bundle b){
        super.onSaveInstanceState(b);
        if(exporting!=null)b.putString("export",exporting.toString());
    }
    protected void onDestroy(){web.destroy();super.onDestroy();}
    public void onBackPressed(){web.evaluateJavascript("back()",r->{if(!"true".equals(r))moveTaskToBack(true);});}
    void emit(String fn,String arg){
        runOnUiThread(()->{if(!isDestroyed())web.evaluateJavascript(fn+"("+JSONObject.quote(arg)+")",null);});
    }
    class Bridge {
        @JavascriptInterface public String get(String key){
            if("tracks".equals(key))return snapshot(data.getString("tree",""));
            return data.getString(key,"");
        }
        @JavascriptInterface public void resumeIndex(){
            int token=generation.incrementAndGet();
            String folder=get("tree");
            scans.execute(()->{
                try{
                    List<JSONObject> todo=new ArrayList<>();
                    JSONArray tracks=new JSONArray(snapshot(folder));
                    for(int i=0;i<tracks.length();i++){
                        JSONObject t=tracks.getJSONObject(i);
                        if(t.optBoolean("_pending"))todo.add(t);
                    }
                    if(token==generation.get())emit("syncIndex",tracks.toString());
                    enrich(folder,todo,token);
                }catch(Exception e){emit("progress","");}
            });
        }
        @JavascriptInterface public void save(String key,String value){
            data.edit().putString(key,value).apply();
            if(key.equals("eq")||key.equals("language")||key.equals("theme"))runOnUiThread(()->{
                if(key.equals("theme"))navigation(value);
                if(Player.live==null)return;
                if(key.equals("eq"))Player.live.applyEq();
                if(key.equals("language"))Player.live.publish(true);
            });
        }
        @JavascriptInterface public String equalizer(){return Player.eqStatus;}
        @JavascriptInterface public String version(){
            try{return getPackageManager().getPackageInfo(getPackageName(),0).versionName;}
            catch(Exception e){return "1.2";}
        }
        @JavascriptInterface public void folder(){runOnUiThread(()->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE),1));}
        @JavascriptInterface public void refresh(){scan(Uri.parse(get("tree")));}
        @JavascriptInterface public void inspectTrack(String id,String file){
            worker.execute(()->{
                try{
                    JSONObject t=new JSONObject().put("id",id).put("file",file).put("title",file.substring(0,file.lastIndexOf('.')));
                    emit("inspected",read(t).toString());
                }catch(Exception e){emit("toast",tr("Ошибка чтения","Could not read tags"));}
            });
        }
        @JavascriptInterface public void copy(String json){
            runOnUiThread(()->{try{
                exporting=new JSONObject(json);
                startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("application/octet-stream").putExtra(Intent.EXTRA_TITLE,exporting.getString("file")),2);
            }catch(Exception e){emit("toast",tr("Не удалось создать файл","Could not create file"));}});
        }
        @JavascriptInterface public void play(String queue,int index){
            try{Player.pending=new JSONArray(queue);}catch(JSONException e){return;}
            runOnUiThread(()->startForegroundService(new Intent(Main.this,Player.class).setAction("start").putExtra("index",index)));
        }
        @JavascriptInterface public void control(String action,int value){
            runOnUiThread(()->{if(Player.live!=null)Player.live.command(action,value);});
        }
        @JavascriptInterface public String state(){return Player.status;}
    }
    protected void onActivityResult(int request,int result,Intent i){
        super.onActivityResult(request,result,i);
        if(result!=RESULT_OK||i==null||i.getData()==null)return;
        Uri uri=i.getData();
        if(request==1){
            try{
                getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);
                scan(uri);
            }catch(Exception e){emit("toast",tr("Нет постоянного доступа к папке","Persistent folder access unavailable"));}
        }else if(request==2){
            JSONObject track=exporting;
            worker.execute(()->export(track,uri));
        }
    }
    static final ExecutorService readers=Executors.newFixedThreadPool(2);
    static final ExecutorService scans=Executors.newSingleThreadExecutor();
    static final java.util.concurrent.atomic.AtomicInteger generation=new java.util.concurrent.atomic.AtomicInteger();
    static final java.util.regex.Pattern AUDIO=java.util.regex.Pattern.compile(
        "(?i).+\\.(mp3|ogg|opus|oga|flac|m4a|aac|wav|amr|aif|aiff|wma|mka|webm|mp2|m4b|3gp)");
    static volatile SQLiteDatabase cache;
    synchronized static SQLiteDatabase index(Context context){
        if(cache==null){
            SQLiteDatabase db=context.openOrCreateDatabase("tracks.db",MODE_PRIVATE,null);
            db.enableWriteAheadLogging();
            db.execSQL("CREATE TABLE IF NOT EXISTS tracks(folder TEXT, uri TEXT, json TEXT, PRIMARY KEY(folder,uri))");
            cache=db;
        }
        return cache;
    }
    String snapshot(String folder){
        if(folder.isEmpty())return "[]";
        StringBuilder json=new StringBuilder("[");
        try(Cursor c=index(this).rawQuery("SELECT json FROM tracks WHERE folder=?",new String[]{folder})){
            while(c.moveToNext()){
                if(json.length()>1)json.append(',');
                json.append(c.getString(0));
            }
        }
        if(json.length()==1&&folder.equals(data.getString("tree","")))return data.getString("tracks","[]");
        return json.append(']').toString();
    }
    void store(String folder,Collection<JSONObject> rows,boolean replace)throws Exception{
        SQLiteDatabase db=index(this);
        db.beginTransactionNonExclusive();
        try(SQLiteStatement insert=db.compileStatement("INSERT OR REPLACE INTO tracks VALUES(?,?,?)")){
            if(replace)db.delete("tracks","folder=?",new String[]{folder});
            insert.bindString(1,folder);
            for(JSONObject t:rows){
                insert.bindString(2,t.getString("id"));
                insert.bindString(3,t.toString());
                insert.executeInsert();
            }
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    void scan(Uri tree){
        int token=generation.incrementAndGet();
        emit("progress",tr("Чтение папки…","Reading folder…"));
        scans.execute(()->{
            try{
                String folder=tree.toString(),root=DocumentsContract.getTreeDocumentId(tree);
                JSONArray saved=new JSONArray(snapshot(folder));
                Map<String,JSONObject> prior=new HashMap<>();
                for(int i=0;i<saved.length();i++){
                    JSONObject t=saved.getJSONObject(i);
                    prior.put(t.getString("id"),t);
                }
                List<JSONObject> all=new ArrayList<>(),pending=new ArrayList<>();
                ArrayDeque<String> dirs=new ArrayDeque<>();
                HashSet<String> seen=new HashSet<>();
                dirs.add(root);
                String[] columns={Document.COLUMN_DOCUMENT_ID,Document.COLUMN_DISPLAY_NAME,Document.COLUMN_MIME_TYPE,
                    Document.COLUMN_SIZE,Document.COLUMN_LAST_MODIFIED};
                while(!dirs.isEmpty()){
                    if(token!=generation.get())return;
                    String dir=dirs.remove();
                    if(!seen.add(dir))continue;
                    Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,dir);
                    try(Cursor c=getContentResolver().query(children,columns,null,null,null)){
                        if(c==null)throw new IOException();
                        while(c.moveToNext()){
                            String id=c.getString(0),file=c.getString(1),mime=c.getString(2);
                            if(Document.MIME_TYPE_DIR.equals(mime)){dirs.add(id);continue;}
                            if(file==null||!AUDIO.matcher(file).matches()||!seen.add(id))continue;
                            String uri=DocumentsContract.buildDocumentUriUsingTree(tree,id).toString();
                            long size=c.isNull(3)?-1:c.getLong(3),modified=c.isNull(4)?0:c.getLong(4);
                            JSONObject t=prior.get(uri);
                            if(t==null||modified<=0||size<0||modified!=t.optLong("_date")||size!=t.optLong("_size",-1)
                                    ||!file.equals(t.optString("file"))||t.optBoolean("_pending")||t.optBoolean("_failed")){
                                t=new JSONObject().put("id",uri).put("file",file).put("_date",modified).put("_size",size)
                                    .put("title",file.substring(0,file.lastIndexOf('.'))).put("_pending",true);
                                pending.add(t);
                            }
                            all.add(t);
                        }
                    }
                }
                if(token!=generation.get())return;
                if(all.isEmpty())throw new FileNotFoundException();
                String old=data.getString("tree","");
                if(!pending.isEmpty()||prior.size()!=all.size())store(folder,all,true);
                if(token!=generation.get())return;
                data.edit().putString("tree",folder).putString("name",root.substring(Math.max(root.lastIndexOf('/'),root.lastIndexOf(':'))+1))
                    .remove("tracks").apply();
                emit("loaded",old);
                enrich(folder,pending,token);
            }catch(Exception e){
                if(token!=generation.get())return;
                emit("progress","");
                emit("toast",e instanceof FileNotFoundException?tr("Аудиофайлы не найдены","No audio files found"):tr("Не удалось прочитать папку. Выберите её заново","Unable to read folder. Select it again"));
            }
        });
    }
    void enrich(String folder,List<JSONObject> work,int token)throws Exception{
        int total=work.size();
        if(total==0)return;
        long last=SystemClock.elapsedRealtime();
        List<JSONObject> batch=new ArrayList<>();
        for(int i=0;i<total;){
            if(token!=generation.get())return;
            int end=Math.min(i+8,total);
            List<Callable<JSONObject>> tasks=new ArrayList<>();
            for(JSONObject t:work.subList(i,end))tasks.add(()->read(t));
            for(Future<JSONObject> f:readers.invokeAll(tasks))batch.add(f.get());
            i=end;
            if(token!=generation.get())return;
            if(i==total||batch.size()>=128||SystemClock.elapsedRealtime()-last>=650){
                store(folder,batch,false);
                JSONObject update=new JSONObject().put("folder",folder).put("done",i).put("total",total)
                    .put("rows",new JSONArray(batch));
                emit("metadata",update.toString());
                batch.clear();
                last=SystemClock.elapsedRealtime();
            }
        }
    }
    JSONObject read(JSONObject t)throws Exception{
        Uri uri=Uri.parse(t.getString("id"));
        boolean ok=false;
        try(ParcelFileDescriptor fd=getContentResolver().openFileDescriptor(uri,"r")){
            Metadata meta=TagLib.getMetadata(fd.dup().detachFd(),false);
            if(meta!=null){
                ok=true;
                for(int j=0;j<keys.length;j++){
                    String[] values=meta.getPropertyMap().get(props[j]);
                    if(values!=null&&values.length>0&&!values[0].trim().isEmpty())t.put(keys[j],values[0]);
                }
                AudioProperties audio=TagLib.getAudioProperties(fd.dup().detachFd(),AudioPropertiesReadStyle.Fast);
                if(audio!=null)t.put("ms",audio.getLength());
            }
        }catch(Exception|LinkageError ignored){}
        if(!ok||t.optLong("ms")<=0){
            MediaMetadataRetriever r=new MediaMetadataRetriever();
            try{
                r.setDataSource(this,uri);
                int[] fields={MediaMetadataRetriever.METADATA_KEY_TITLE,MediaMetadataRetriever.METADATA_KEY_ARTIST,
                    MediaMetadataRetriever.METADATA_KEY_ALBUM,MediaMetadataRetriever.METADATA_KEY_GENRE,
                    MediaMetadataRetriever.METADATA_KEY_YEAR,MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER,
                    MediaMetadataRetriever.METADATA_KEY_COMPOSER};
                for(int j=0;j<fields.length;j++){
                    String value=r.extractMetadata(fields[j]);
                    if(value!=null&&!value.trim().isEmpty()&&(!ok||!t.has(keys[j])))t.put(keys[j],value);
                }
                t.put("ms",r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
                ok=true;
            }catch(Exception ignored){}finally{try{r.release();}catch(Exception ignored){}}
        }
        t.remove("_pending");
        if(!ok)t.put("_failed",true);
        return t;
    }
    void transfer(InputStream input,OutputStream output)throws IOException{
        try(InputStream in=input;OutputStream out=output){
            byte[] buf=new byte[65536];int n;
            while((n=in.read(buf))!=-1)out.write(buf,0,n);
        }
    }
    void export(JSONObject t,Uri dest){
        File tmp=null;
        try{
            Uri src=Uri.parse(t.getString("id"));
            if(src.equals(dest))throw new IOException();
            tmp=File.createTempFile("tag",t.getString("file").substring(t.getString("file").lastIndexOf('.')),getCacheDir());
            transfer(getContentResolver().openInputStream(src),new FileOutputStream(tmp));
            Metadata m=TagLib.getMetadata(ParcelFileDescriptor.open(tmp,ParcelFileDescriptor.MODE_READ_ONLY).detachFd(),false);
            if(m==null)throw new IOException();
            HashMap<String,String[]> map=m.getPropertyMap();
            for(int j=0;j<keys.length;j++){
                String value=t.optString(keys[j]);
                if(value.isEmpty())map.remove(props[j]);
                else if(!map.containsKey(props[j])||!value.equals(map.get(props[j])[0]))map.put(props[j],new String[]{value});
            }
            if(!TagLib.savePropertyMap(ParcelFileDescriptor.open(tmp,ParcelFileDescriptor.MODE_READ_WRITE).detachFd(),map))throw new IOException();
            transfer(new FileInputStream(tmp),getContentResolver().openOutputStream(dest,"wt"));
            emit("toast",tr("Копия с тегами сохранена","Tagged copy saved"));
        }catch(Exception|LinkageError e){emit("toast",tr("Запись тегов не удалась. Проверьте формат и свободное место","Failed to write tags. Check the format and available storage"));}
        finally{if(tmp!=null)tmp.delete();}
    }
}

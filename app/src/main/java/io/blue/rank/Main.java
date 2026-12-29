package io.blue.rank;

import android.app.*;
import android.content.*;
import android.database.Cursor;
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
        @JavascriptInterface public String get(String key){return data.getString(key,"");}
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
            catch(Exception e){return "1.1";}
        }
        @JavascriptInterface public void folder(){runOnUiThread(()->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE),1));}
        @JavascriptInterface public void refresh(){scan(Uri.parse(get("tree")));}
        @JavascriptInterface public void copy(String json){
            runOnUiThread(()->{try{
                exporting=new JSONObject(json);
                startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("application/octet-stream").putExtra(Intent.EXTRA_TITLE,exporting.getString("file")),2);
            }catch(Exception e){emit("toast",tr("Не удалось создать файл","Could not create file"));}});
        }
        @JavascriptInterface public void play(String queue,int index){
            Player.pending=queue;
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
    void scan(Uri tree){
        emit("progress",tr("Чтение папки…","Reading folder…"));
        worker.execute(()->{
            try{
                JSONArray all=new JSONArray();
                String root=DocumentsContract.getTreeDocumentId(tree);
                ArrayDeque<String> dirs=new ArrayDeque<>();
                HashSet<String> seen=new HashSet<>();
                dirs.add(root);
                String[] columns={Document.COLUMN_DOCUMENT_ID,Document.COLUMN_DISPLAY_NAME,Document.COLUMN_MIME_TYPE};
                while(!dirs.isEmpty()){
                    String dir=dirs.remove();
                    if(!seen.add(dir))continue;
                    Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,dir);
                    try(Cursor c=getContentResolver().query(children,columns,null,null,null)){
                        if(c==null)throw new IOException();
                        while(c.moveToNext()){
                            String id=c.getString(0),file=c.getString(1),mime=c.getString(2);
                            if(Document.MIME_TYPE_DIR.equals(mime)){dirs.add(id);continue;}
                            if(file==null||!file.matches("(?i).+\\.(mp3|ogg|opus|oga|flac|m4a|aac|wav|amr|aif|aiff|wma|mka|webm|mp2|m4b|3gp)"))continue;
                            Uri uri=DocumentsContract.buildDocumentUriUsingTree(tree,id);
                            all.put(read(uri,file));
                            if(all.length()%20==0)emit("progress",tr("Найдено треков · ","Tracks found · ")+all.length());
                        }
                    }
                }
                if(all.length()==0)throw new FileNotFoundException();
                String old=data.getString("tree","");
                data.edit().putString("tree",tree.toString()).putString("name",root.substring(Math.max(root.lastIndexOf('/'),root.lastIndexOf(':'))+1))
                    .putString("tracks",all.toString()).apply();
                emit("loaded",old);
            }catch(Exception e){emit("progress","");emit("toast",e instanceof FileNotFoundException?tr("Аудиофайлы не найдены","No audio files found"):tr("Не удалось прочитать папку. Выберите её заново","Unable to read folder. Select it again"));}
        });
    }
    JSONObject read(Uri uri,String file)throws Exception{
        JSONObject t=new JSONObject().put("id",uri.toString()).put("file",file);
        MediaMetadataRetriever r=new MediaMetadataRetriever();
        try{
            r.setDataSource(this,uri);
            int[] fields={MediaMetadataRetriever.METADATA_KEY_TITLE,MediaMetadataRetriever.METADATA_KEY_ARTIST,
                MediaMetadataRetriever.METADATA_KEY_ALBUM,MediaMetadataRetriever.METADATA_KEY_GENRE,
                MediaMetadataRetriever.METADATA_KEY_YEAR,MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER,
                MediaMetadataRetriever.METADATA_KEY_COMPOSER};
            for(int j=0;j<fields.length;j++)t.put(keys[j],r.extractMetadata(fields[j]));
            t.put("ms",r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
        }catch(Exception ignored){}finally{try{r.release();}catch(Exception ignored){}}
        try(ParcelFileDescriptor fd=getContentResolver().openFileDescriptor(uri,"r")){
            Metadata meta=TagLib.getMetadata(fd.detachFd(),false);
            if(meta!=null)for(int j=0;j<keys.length;j++){
                String[] values=meta.getPropertyMap().get(props[j]);
                if(values!=null&&values.length>0)t.put(keys[j],values[0]);
            }
        }catch(Exception|LinkageError ignored){}
        if(t.optString("title").trim().isEmpty())t.put("title",file.substring(0,file.lastIndexOf('.')));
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

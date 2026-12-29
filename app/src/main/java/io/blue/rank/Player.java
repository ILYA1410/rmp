package io.blue.rank;
import android.app.*;
import android.content.*;
import android.media.*;
import android.media.session.*;
import android.net.Uri;
import android.os.*;
import android.widget.Toast;
import org.json.*;

public class Player extends Service {
    static volatile String status="{}";
    static volatile JSONArray pending;
    static Player live;
    MediaPlayer mp;
    android.media.audiofx.Equalizer eq;
    static volatile String eqStatus="idle";
    static final int[] CENTERS={60,230,910,3600,14000};
    void releaseEq(){
        if(eq!=null){
            try{eq.release();}catch(RuntimeException ignored){}
            eq=null;
        }
        eqStatus="idle";
    }
    void applyEq(){
        if(!ready)return;
        try{
            JSONObject settings=new JSONObject(getSharedPreferences("library",0).getString("eq","{}"));
            if(!settings.optBoolean("on")){releaseEq();return;}
            if(eq==null)eq=new android.media.audiofx.Equalizer(0,mp.getAudioSessionId());
            JSONArray levels=settings.getJSONArray("levels");
            short[] range=eq.getBandLevelRange();
            if(eq.getNumberOfBands()==0)throw new IllegalStateException();
            // Interpolate the five controls onto the device's actual logarithmic frequency scale.
            for(short band=0;band<eq.getNumberOfBands();band++){
                double hz=eq.getCenterFreq(band)/1000.0;
                int k=0;
                while(k<3 && hz>CENTERS[k+1])k++;
                double x=Math.log(Math.max(1,hz)/CENTERS[k])/Math.log((double)CENTERS[k+1]/CENTERS[k]);
                x=Math.min(1,Math.max(0,x));
                long gain=Math.round(100*((1-x)*levels.getDouble(k)+x*levels.getDouble(k+1)));
                eq.setBandLevel(band,(short)Math.min(range[1],Math.max(range[0],gain)));
            }
            if(eq.setEnabled(true)!=0)throw new IllegalStateException();
            eqStatus="active";
        }catch(Exception e){releaseEq();eqStatus="unavailable";}
    }
    MediaSession session;
    AudioManager audio;
    AudioFocusRequest focus;
    JSONArray queue;
    int index;
    boolean ready,resume;
    Handler handler=new Handler(Looper.getMainLooper());
    Runnable ticker=new Runnable(){public void run(){publish(false);handler.postDelayed(this,450);}};
    BroadcastReceiver noisy=new BroadcastReceiver(){
        public void onReceive(Context c,Intent i){command("pause",0);}
    };
    public IBinder onBind(Intent i){return null;}
    String tr(String ru,String en){
        return "en".equals(getSharedPreferences("library",0).getString("language","ru"))?en:ru;
    }
    public void onCreate(){
        super.onCreate();
        live=this;
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("music","RMP",NotificationManager.IMPORTANCE_LOW));
        audio=getSystemService(AudioManager.class);
        focus=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setOnAudioFocusChangeListener(change->{
                if(change==AudioManager.AUDIOFOCUS_GAIN){if(resume)command("play",0);}
                else if(ready&&mp.isPlaying()){
                    command("pause",0);
                    resume=change!=AudioManager.AUDIOFOCUS_LOSS;
                }
            }).build();
        session=new MediaSession(this,"RMP");
        session.setCallback(new MediaSession.Callback(){
            public void onPause(){command("pause",0);}
            public void onPlay(){command("play",0);}
            public void onSkipToNext(){command("next",0);}
            public void onSkipToPrevious(){command("prev",0);}
            public void onSeekTo(long ms){command("seek",(int)ms);}
            public void onStop(){stopSelf();}
        });
        session.setActive(true);
        registerReceiver(noisy,new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY));
        handler.post(ticker);
    }
    public int onStartCommand(Intent intent,int flags,int id){
        if("start".equals(intent.getAction())){
            try{
                queue=pending;
                load(intent.getIntExtra("index",0));
            }catch(Exception e){fail();}
        }else if(queue!=null)command(intent.getAction(),0);
        else stopSelf();
        return START_NOT_STICKY;
    }
    void load(int n){
        index=Math.floorMod(n,queue.length());
        ready=resume=false;
        releaseEq();
        if(mp!=null)mp.release();
        mp=new MediaPlayer();
        publish(true);
        try{
            mp.setWakeMode(this,PowerManager.PARTIAL_WAKE_LOCK);
            mp.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            mp.setOnPreparedListener(p->{if(p==mp){ready=true;applyEq();command("play",0);}});
            mp.setOnCompletionListener(p->{if(p==mp)load(index+1);});
            mp.setOnErrorListener((p,a,b)->{if(p==mp)fail();return true;});
            mp.setDataSource(this,Uri.parse(queue.getJSONObject(index).getString("id")));
            mp.prepareAsync();
        }catch(Exception e){fail();}
    }
    void fail(){
        ready=false;
        Toast.makeText(this,tr("Файл недоступен или кодек не поддерживается","File unavailable or codec unsupported"),Toast.LENGTH_SHORT).show();
        stopSelf();
    }
    void command(String action,int value){
        resume=false;
        if("stop".equals(action)){stopSelf();return;}
        if("next".equals(action)){load(index+1);return;}
        if("prev".equals(action)){load(index-1);return;}
        if(!ready)return;
        if("seek".equals(action))mp.seekTo(value);
        else if("pause".equals(action)||("toggle".equals(action)&&mp.isPlaying()))mp.pause();
        else if(audio.requestAudioFocus(focus)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED)mp.start();
        publish(true);
    }
    Notification.Action button(int icon,String title,String action){
        return new Notification.Action.Builder(icon,title,PendingIntent.getService(this,0,new Intent(this,Player.class).setAction(action),PendingIntent.FLAG_IMMUTABLE)).build();
    }
    void publish(boolean notification){
        if(queue==null||mp==null)return;
        try{
            JSONObject t=queue.getJSONObject(index);
            int pos=ready?mp.getCurrentPosition():0,duration=ready?mp.getDuration():0;
            boolean playing=ready&&mp.isPlaying();
            status=new JSONObject().put("id",t.getString("id")).put("pos",pos).put("ms",duration).put("on",playing).toString();
            if(!notification)return;
            String title=t.optString("title"),artist=t.optString("artist");
            session.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE,title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST,artist).putLong(MediaMetadata.METADATA_KEY_DURATION,duration).build());
            session.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_SKIP_TO_NEXT|PlaybackState.ACTION_SKIP_TO_PREVIOUS|PlaybackState.ACTION_SEEK_TO|PlaybackState.ACTION_PLAY_PAUSE)
                .setState(playing?PlaybackState.STATE_PLAYING:PlaybackState.STATE_PAUSED,pos,playing?1:0).build());
            Notification note=new Notification.Builder(this,"music").setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle(title).setContentText(artist).setShowWhen(false)
                .setContentIntent(PendingIntent.getActivity(this,0,new Intent(this,Main.class),PendingIntent.FLAG_IMMUTABLE))
                .addAction(button(android.R.drawable.ic_media_previous,tr("Назад","Previous"),"prev"))
                .addAction(button(playing?android.R.drawable.ic_media_pause:android.R.drawable.ic_media_play,playing?tr("Пауза","Pause"):tr("Играть","Play"),"toggle"))
                .addAction(button(android.R.drawable.ic_media_next,tr("Далее","Next"),"next"))
                .addAction(button(android.R.drawable.ic_menu_close_clear_cancel,tr("Закрыть","Close"),"stop"))
                .setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0,1,2)).build();
            startForeground(1,note);
        }catch(JSONException e){fail();}
    }
    public void onDestroy(){
        live=null;status="{}";
        handler.removeCallbacks(ticker);
        unregisterReceiver(noisy);
        releaseEq();
        if(mp!=null)mp.release();
        session.release();audio.abandonAudioFocusRequest(focus);
        super.onDestroy();
    }
}

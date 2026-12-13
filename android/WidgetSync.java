package io.striumve.leetodo;

import android.app.job.*;
import android.content.*;
import org.json.*;

public class WidgetSync extends JobService {
    static void schedule(Context c){
        if(Store.prefs(c).getString("pair","").isEmpty())return;
        try{
            JobInfo job=new JobInfo.Builder(41,new ComponentName(c,WidgetSync.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build();
            c.getSystemService(JobScheduler.class).schedule(job);
        }catch(RuntimeException blocked){
            android.util.Log.w("LeeToDo","Background sync unavailable, will sync on resume",blocked);
        }
    }
    public boolean onStartJob(JobParameters params){
        new Thread(()->{
            try{
                String pair=Store.prefs(this).getString("pair","");
                if(!pair.isEmpty()){
                    JSONObject request=new JSONObject().put("pair",pair).put("tasks",Store.read(this));
                    JSONArray result=new JSONArray(Main.sync(request));
                    synchronized(Store.class){
                        if(pair.equals(Store.prefs(this).getString("pair","")))
                            Store.exchange(this,result,pair);
                    }
                }
            }catch(Exception ignored){
                // The foreground sync also sends every locally saved edit.
            }finally{jobFinished(params,false);}
        }).start();
        return true;
    }
    public boolean onStopJob(JobParameters params){return true;}
}

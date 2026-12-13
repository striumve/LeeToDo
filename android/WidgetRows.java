package io.striumve.leetodo;

import android.content.*;
import android.view.View;
import android.widget.*;
import java.util.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import org.json.*;

public class WidgetRows extends RemoteViewsService {
    public RemoteViewsFactory onGetViewFactory(Intent intent){
        return new Rows(getApplicationContext(),intent.getBooleanExtra("ddl",false));
    }
    static class Rows implements RemoteViewsFactory {
        private final Context context;
        private final boolean ddl;
        private final List<JSONObject> items=new ArrayList<>();
        Rows(Context context,boolean ddl){this.context=context;this.ddl=ddl;}
        public void onCreate(){onDataSetChanged();}
        public void onDestroy(){items.clear();}
        public void onDataSetChanged(){
            items.clear();
            try{
                load(Store.read(context));
            }catch(JSONException ignored){}
        }
        void load(JSONArray data)throws JSONException{
                items.clear();
                for(int i=0;i<data.length();i++){
                    JSONObject t=data.getJSONObject(i);
                    if(!t.getBoolean("done")&&!t.getBoolean("deleted")&&(t.getLong("due")!=0)==ddl)
                        items.add(t);
                }
                SharedPreferences prefs=Store.prefs(context);
                String mode=prefs.getString("sort","due");
                Map<String,Integer> rank=new HashMap<>();
                JSONArray order=new JSONArray(prefs.getString("order","[]"));
                for(int i=0;i<order.length();i++)rank.put(order.getString(i),i);
                java.text.Collator collator=java.text.Collator.getInstance(Locale.CHINA);
                items.sort((a,b)->{
                    int compare=0;
                    if(mode.equals("manual"))compare=Integer.compare(rank.getOrDefault(a.optString("id"),-1),
                        rank.getOrDefault(b.optString("id"),-1));
                    if(mode.equals("title"))compare=collator.compare(a.optString("title"),b.optString("title"));
                    if(mode.equals("due"))compare=Long.compare(a.optLong("due"),b.optLong("due"));
                    return compare!=0?compare:Long.compare(b.optLong("updated"),a.optLong("updated"));
                });
        }
        public int getCount(){return items.size();}
        public int getViewTypeCount(){return 1;}
        public boolean hasStableIds(){return true;}
        public long getItemId(int i){
            return i<0||i>=items.size()?0:UUID.fromString(items.get(i).optString("id")).getLeastSignificantBits();
        }
        public RemoteViews getLoadingView(){return null;}
        public RemoteViews getViewAt(int i){
            if(i<0||i>=items.size())return null;
            JSONObject t=items.get(i);
            RemoteViews row=new RemoteViews(context.getPackageName(),R.layout.item);
            row.setTextViewText(R.id.title,t.optString("title"));
            row.setOnClickFillInIntent(R.id.task_row,new Intent().putExtra("open",true));
            row.setOnClickFillInIntent(R.id.content,new Intent().putExtra("open",true));
            row.setContentDescription(R.id.check,"完成 "+t.optString("title"));
            row.setOnClickFillInIntent(R.id.check,new Intent().putExtra("id",t.optString("id"))
                .putExtra("version",t.optLong("updated")));
            row.setViewVisibility(R.id.date,ddl?View.VISIBLE:View.GONE);
            if(ddl){
                long due=t.optLong("due");
                LocalDateTime d=LocalDateTime.ofInstant(Instant.ofEpochMilli(due),ZoneId.systemDefault());
                row.setTextViewText(R.id.date,d.format(DateTimeFormatter.ofPattern(due%60000==59999?"MM-dd":"MM-dd HH:mm")));
                row.setTextColor(R.id.date,due<System.currentTimeMillis()?0xffb74130:0xff8a532d);
            }
            return row;
        }
    }
}

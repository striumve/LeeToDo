package io.striumve.leetodo;
import android.app.PendingIntent;
import android.appwidget.*;
import android.content.*;
import android.net.Uri;
import android.view.View;
import android.widget.RemoteViews;
import java.util.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import org.json.*;

public class Widget extends AppWidgetProvider {
    private static final int SIZE=4;
    public void onUpdate(Context c,AppWidgetManager manager,int[] ids){refresh(c);}
    public void onReceive(Context c,Intent intent){
        String action=intent.getAction();
        if("complete".equals(action)){
            try{Store.done(c,intent.getStringExtra("id"),intent.getLongExtra("version",-1));}
            catch(JSONException ignored){}
        }else if("todoPage".equals(action)||"ddlPage".equals(action)){
            Store.prefs(c).edit().putInt(action,intent.getIntExtra("next",0)).apply();
            refresh(c);
        }else super.onReceive(c,intent);
    }
    static void refresh(Context c){
        try{
            JSONArray tasks=Store.read(c);
            List<JSONObject> todo=new ArrayList<>(),ddl=new ArrayList<>();
            for(int i=0;i<tasks.length();i++){
                JSONObject item=tasks.getJSONObject(i);
                if(!item.getBoolean("done")&&!item.getBoolean("deleted"))
                    (item.getLong("due")==0?todo:ddl).add(item);
            }
            todo.sort((a,b)->Long.compare(b.optLong("updated"),a.optLong("updated")));
            ddl.sort((a,b)->Long.compare(a.optLong("due"),b.optLong("due")));
            RemoteViews views=new RemoteViews(c.getPackageName(),R.layout.widget);
            column(c,views,todo,false);
            column(c,views,ddl,true);
            AppWidgetManager.getInstance(c).updateAppWidget(new ComponentName(c,Widget.class),views);
        }catch(JSONException ignored){}
    }
    static void column(Context c,RemoteViews views,List<JSONObject> items,boolean ddl)throws JSONException{
        int header=ddl?R.id.ddl_title:R.id.todo_title;
        int add=ddl?R.id.ddl_add:R.id.todo_add;
        int rows=ddl?R.id.ddl_rows:R.id.todo_rows;
        int footer=ddl?R.id.ddl_page:R.id.todo_page;
        int flags=PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT;
        String key=ddl?"ddlPage":"todoPage";
        int pages=Math.max(1,(items.size()+SIZE-1)/SIZE);
        int page=Store.prefs(c).getInt(key,0)%pages;
        PendingIntent open=PendingIntent.getActivity(c,0,new Intent(c,Main.class)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP),flags);
        PendingIntent create=PendingIntent.getActivity(c,add,new Intent(c,QuickAdd.class)
            .setAction(ddl?"ddl":"todo").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),flags);
        views.setTextViewText(header,(ddl?"DDL":"Todo")+" · "+items.size());
        views.setOnClickPendingIntent(header,open);
        views.setOnClickPendingIntent(add,create);
        views.setTextViewText(footer,pages>1?(page+1)+" / "+pages+"   下一页 ›":items.isEmpty()?"＋ 添加":"查看清单 ›");
        views.setOnClickPendingIntent(footer,pages>1?PendingIntent.getBroadcast(c,footer,
            new Intent(c,Widget.class).setAction(key).putExtra("next",(page+1)%pages),flags):items.isEmpty()?create:open);
        views.removeAllViews(rows);
        for(int i=0;i<SIZE;i++){
            int index=page*SIZE+i;
            RemoteViews row=new RemoteViews(c.getPackageName(),R.layout.item);
            if(index<items.size()){
                JSONObject t=items.get(index);
                String title=t.getString("title"),id=t.getString("id");
                long version=t.getLong("updated");
                row.setTextViewText(R.id.title,title);
                row.setContentDescription(R.id.check,"完成 "+title);
                row.setOnClickPendingIntent(R.id.check,PendingIntent.getBroadcast(c,0,
                    new Intent(c,Widget.class).setAction("complete").setData(Uri.parse("leetodo://done/"+id+"/"+version))
                        .putExtra("id",id).putExtra("version",version),flags));
                row.setOnClickPendingIntent(R.id.content,open);
                if(ddl){
                    long due=t.getLong("due");
                    LocalDateTime d=LocalDateTime.ofInstant(Instant.ofEpochMilli(due),ZoneId.systemDefault());
                    String stamp=d.format(DateTimeFormatter.ofPattern(due%60000==59999?"MM-dd":"MM-dd HH:mm"));
                    row.setTextViewText(R.id.date,stamp);
                    if(due<System.currentTimeMillis())row.setTextColor(R.id.date,0xffb74130);
                }else row.setViewVisibility(R.id.date,View.GONE);
            }else{
                row.setViewVisibility(R.id.check,View.INVISIBLE);
                row.setViewVisibility(R.id.date,View.GONE);
                if(index==0){
                    row.setTextViewText(R.id.title,"暂无任务");
                    row.setTextColor(R.id.title,0xff647970);
                    row.setOnClickPendingIntent(R.id.content,create);
                }
            }
            views.addView(rows,row);
        }
    }
}

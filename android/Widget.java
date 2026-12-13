package io.striumve.leetodo;

import android.app.PendingIntent;
import android.appwidget.*;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import android.widget.RemoteViews;
import org.json.*;

public class Widget extends AppWidgetProvider {
    public void onUpdate(Context c,AppWidgetManager manager,int[] ids){refresh(c);}
    public void onReceive(Context c,Intent intent){
        if("complete".equals(intent.getAction())){
            try{Store.done(c,intent.getStringExtra("id"),intent.getLongExtra("version",-1));}
            catch(JSONException ignored){}
        }else super.onReceive(c,intent);
    }
    static void refresh(Context c){
        AppWidgetManager manager=AppWidgetManager.getInstance(c);
        int[] ids=manager.getAppWidgetIds(new ComponentName(c,Widget.class));
        if(ids.length==0)return;
        try{
            JSONArray tasks=Store.read(c);
            int todo=0,ddl=0;
            for(int i=0;i<tasks.length();i++){
                JSONObject t=tasks.getJSONObject(i);
                if(t.getBoolean("done")||t.getBoolean("deleted"))continue;
                if(t.getLong("due")==0)todo++;else ddl++;
            }
            for(int id:ids){
                RemoteViews views=new RemoteViews(c.getPackageName(),R.layout.widget);
                column(c,views,id,todo,false);
                column(c,views,id,ddl,true);
                manager.updateAppWidget(id,views);
            }
            manager.notifyAppWidgetViewDataChanged(ids,R.id.todo_rows);
            manager.notifyAppWidgetViewDataChanged(ids,R.id.ddl_rows);
        }catch(JSONException ignored){}
    }
    static void column(Context c,RemoteViews v,int id,int count,boolean ddl){
        int header=ddl?R.id.ddl_title:R.id.todo_title;
        int add=ddl?R.id.ddl_add:R.id.todo_add;
        int rows=ddl?R.id.ddl_rows:R.id.todo_rows;
        int flags=PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT;
        v.setTextViewText(header,(ddl?"DDL":"Todo")+" · "+count);
        v.setOnClickPendingIntent(header,PendingIntent.getActivity(c,0,new Intent(c,Main.class)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP),flags));
        v.setOnClickPendingIntent(add,PendingIntent.getActivity(c,add,new Intent(c,QuickAdd.class)
            .setAction(ddl?"ddl":"todo").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),flags));
        Uri uri=Uri.parse("leetodo://widget/"+id+"/"+rows);
        v.setRemoteAdapter(rows,new Intent(c,WidgetRows.class).setData(uri).putExtra("ddl",ddl));
        v.setEmptyView(rows,ddl?R.id.ddl_empty:R.id.todo_empty);
        // List rows supply the task ID and revision to this explicit receiver.
        int mutable=Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0;
        v.setPendingIntentTemplate(rows,PendingIntent.getBroadcast(c,rows,
            new Intent(c,Widget.class).setAction("complete").setData(uri),mutable|PendingIntent.FLAG_UPDATE_CURRENT));
    }
}

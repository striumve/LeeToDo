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
    static Intent open(Context c,boolean ddl){
        return new Intent(c,Main.class).setAction(ddl?"show.ddl":"show.todo")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
    }
    static void refresh(Context c){
        c=c.getApplicationContext();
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
            boolean direct=Build.VERSION.SDK_INT>=31&&todo+ddl<=150;
            for(int id:ids){
                RemoteViews views=new RemoteViews(c.getPackageName(),R.layout.widget);
                column(c,views,id,todo,false,direct?tasks:null);
                column(c,views,id,ddl,true,direct?tasks:null);
                manager.updateAppWidget(id,views);
            }
            if(!direct){
                manager.notifyAppWidgetViewDataChanged(ids,R.id.todo_rows);
                manager.notifyAppWidgetViewDataChanged(ids,R.id.ddl_rows);
            }
        }catch(JSONException|RuntimeException failure){
            android.util.Log.w("LeeToDo","Widget refresh failed",failure);
        }
    }
    static void column(Context c,RemoteViews v,int id,int count,boolean ddl,JSONArray snapshot)throws JSONException{
        int header=ddl?R.id.ddl_title:R.id.todo_title;
        int add=ddl?R.id.ddl_add:R.id.todo_add;
        int rows=ddl?R.id.ddl_rows:R.id.todo_rows;
        int flags=PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT;
        v.setTextViewText(header,(ddl?"DDL":"Todo")+" · "+count);
        PendingIntent launch=PendingIntent.getActivity(c,header,open(c,ddl),flags);
        v.setOnClickPendingIntent(header,launch);
        v.setOnClickPendingIntent(ddl?R.id.ddl_column:R.id.todo_column,launch);
        v.setOnClickPendingIntent(ddl?R.id.ddl_empty:R.id.todo_empty,launch);
        if(!ddl)v.setOnClickPendingIntent(R.id.widget_root,launch);
        v.setOnClickPendingIntent(add,PendingIntent.getActivity(c,add,new Intent(c,QuickAdd.class)
            .setAction(ddl?"ddl":"todo").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),flags));
        Uri uri=Uri.parse("leetodo://widget/"+id+"/"+rows);
        if(snapshot!=null){
            WidgetRows.Rows data=new WidgetRows.Rows(c,ddl);
            data.load(snapshot);
            RemoteViews.RemoteCollectionItems.Builder collection=new RemoteViews.RemoteCollectionItems.Builder()
                .setHasStableIds(true).setViewTypeCount(1);
            for(int i=0;i<data.getCount();i++)collection.addItem(data.getItemId(i),data.getViewAt(i));
            v.setRemoteAdapter(rows,collection.build());
        }else{
            v.setRemoteAdapter(rows,new Intent(c,WidgetRows.class).setData(uri).putExtra("ddl",ddl));
        }
        v.setEmptyView(rows,ddl?R.id.ddl_empty:R.id.todo_empty);
        // An activity template handles both check and open without a broadcast trampoline.
        int mutable=Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0;
        v.setPendingIntentTemplate(rows,PendingIntent.getActivity(c,rows,
            new Intent(c,WidgetAction.class).setData(uri).putExtra("ddl",ddl)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_NO_ANIMATION),
            mutable|PendingIntent.FLAG_UPDATE_CURRENT));
    }
}

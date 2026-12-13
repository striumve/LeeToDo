package io.striumve.leetodo;
import android.app.PendingIntent;
import android.appwidget.*;
import android.content.*;
import android.widget.RemoteViews;
import org.json.*;

public class Widget extends AppWidgetProvider {
    public void onUpdate(Context c,AppWidgetManager manager,int[] ids){ refresh(c); }
    static void refresh(Context c){
        try {
            JSONObject data=new JSONObject(c.getSharedPreferences("widget",0).getString("list","{}"));
            RemoteViews views=new RemoteViews(c.getPackageName(),R.layout.widget);
            views.setTextViewText(R.id.heading,"LeeToDo    ·    "+data.optInt("total")+" 项待完成");
            int[] rows={R.id.task0,R.id.task1,R.id.task2,R.id.task3,R.id.task4,R.id.task5};
            JSONArray items=data.optJSONArray("rows");
            for(int i=0;i<rows.length;i++)
                views.setTextViewText(rows[i],items!=null&&i<items.length()?"○  "+items.getString(i):
                    i==0?"轻触打开清单":"");
            views.setOnClickPendingIntent(R.id.card,PendingIntent.getActivity(c,0,new Intent(c,Main.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE));
            AppWidgetManager.getInstance(c).updateAppWidget(new ComponentName(c,Widget.class),views);
        }catch(JSONException ignored){}
    }
}

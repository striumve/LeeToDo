package io.striumve.leetodo;

import android.content.*;
import java.util.*;
import org.json.*;

final class Store {
    static SharedPreferences prefs(Context c){
        return c.getSharedPreferences("widget",Context.MODE_PRIVATE);
    }
    static JSONArray read(Context c)throws JSONException{
        return new JSONArray(prefs(c).getString("tasks","[]"));
    }
    static boolean newer(JSONObject a, JSONObject b)throws JSONException{
        long x=a.getLong("updated"),y=b.getLong("updated");
        return x>y || (x==y && a.getString("device").compareTo(b.getString("device"))>0);
    }
    // Return only native edits missing from the caller's snapshot.
    static synchronized String exchange(Context c,JSONArray incoming,String pair)throws JSONException{
        SharedPreferences p=prefs(c);
        JSONArray local=read(c),extra=new JSONArray();
        Map<String,JSONObject> byId=new LinkedHashMap<>();
        for(int i=0;i<incoming.length();i++){
            JSONObject item=incoming.getJSONObject(i);
            byId.put(item.getString("id"),item);
        }
        for(int i=0;i<local.length();i++){
            JSONObject item=local.getJSONObject(i);
            String id=item.getString("id");
            if(!byId.containsKey(id)||newer(item,byId.get(id))){
                byId.put(id,item);
                extra.put(item);
            }
        }
        String tasks=new JSONArray(byId.values()).toString();
        boolean changed=!tasks.equals(p.getString("tasks",null));
        if(changed||!pair.equals(p.getString("pair",""))){
            p.edit().putString("tasks",tasks).putString("pair",pair).apply();
            if(changed)Widget.refresh(c);
        }
        return extra.toString();
    }
    static synchronized void done(Context c,String id,long version)throws JSONException{
        JSONArray items=read(c);
        for(int i=0;i<items.length();i++){
            JSONObject t=items.getJSONObject(i);
            if(t.getString("id").equals(id)&&t.getLong("updated")==version&&!t.getBoolean("deleted")&&!t.getBoolean("done")){
                t.put("done",true).put("updated",Math.max(System.currentTimeMillis(),version+1))
                    .put("device",UUID.randomUUID().toString());
                commit(c,items);
                return;
            }
        }
        Widget.refresh(c);
    }
    static synchronized void add(Context c,String title,long due)throws JSONException{
        JSONArray items=read(c);
        items.put(new JSONObject().put("id",UUID.randomUUID().toString()).put("title",title)
            .put("due",due).put("note","").put("done",false).put("deleted",false)
            .put("updated",System.currentTimeMillis()).put("device",UUID.randomUUID().toString()));
        commit(c,items);
    }
    private static void commit(Context c,JSONArray items)throws JSONException{
        // Finish the local write before the widget action exits or any job is submitted.
        if(!prefs(c).edit().putString("tasks",items.toString()).commit())
            throw new JSONException("Local write failed");
        Widget.refresh(c);
        WidgetSync.schedule(c);
    }
}

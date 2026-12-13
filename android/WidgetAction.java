package io.striumve.leetodo;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;
import org.json.JSONException;

public class WidgetAction extends Activity {
    public void onCreate(Bundle state){
        super.onCreate(state);
        Intent intent=getIntent();
        try{
            if(intent.hasExtra("id")){
                Store.done(this,intent.getStringExtra("id"),intent.getLongExtra("version",-1));
            }else{
                startActivity(Widget.open(this,intent.getBooleanExtra("ddl",false)));
            }
        }catch(JSONException e){
            Toast.makeText(this,"未能保存，请打开清单重试",Toast.LENGTH_SHORT).show();
        }finally{finish();}
    }
}

package io.striumve.leetodo;

import android.app.*;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import android.text.InputFilter;
import java.time.*;
import java.time.format.DateTimeFormatter;
import org.json.JSONException;

public class QuickAdd extends Activity {
    private LocalDate day=LocalDate.now();
    private LocalTime time=LocalTime.of(18,0);
    private Button dateButton,timeButton;
    private void labels(){
        dateButton.setText(day.toString());
        timeButton.setText(time.format(DateTimeFormatter.ofPattern("HH:mm")));
    }
    public void onCreate(Bundle state){
        super.onCreate(state);
        boolean ddl="ddl".equals(getIntent().getAction());
        if(state!=null){
            day=LocalDate.parse(state.getString("day"));
            time=LocalTime.parse(state.getString("time"));
        }
        int gap=(int)(20*getResources().getDisplayMetrics().density);
        LinearLayout box=new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(gap,gap,gap,gap);
        TextView header=new TextView(this);
        header.setText(ddl?"添加 DDL":"添加待办");
        header.setTextColor(0xff166650);header.setTextSize(20);
        box.addView(header);
        EditText title=new EditText(this);
        title.setSingleLine(true);
        title.setHint("任务名称");
        title.setFilters(new InputFilter[]{new InputFilter.LengthFilter(200)});
        if(state!=null)title.setText(state.getString("title"));
        box.addView(title);
        CheckBox precise=new CheckBox(this);
        if(ddl){
            dateButton=new Button(this);timeButton=new Button(this);
            labels();
            dateButton.setOnClickListener(v->new DatePickerDialog(this,(picker,y,m,d)->{
                day=LocalDate.of(y,m+1,d);labels();
            },day.getYear(),day.getMonthValue()-1,day.getDayOfMonth()).show());
            timeButton.setOnClickListener(v->new TimePickerDialog(this,(picker,h,m)->{
                time=LocalTime.of(h,m);labels();
            },time.getHour(),time.getMinute(),true).show());
            precise.setText("指定具体时间");
            precise.setOnCheckedChangeListener((button,checked)->timeButton.setVisibility(checked?View.VISIBLE:View.GONE));
            timeButton.setVisibility(View.GONE);
            precise.setChecked(state!=null&&state.getBoolean("precise"));
            box.addView(dateButton);box.addView(precise);box.addView(timeButton);
        }
        LinearLayout actions=new LinearLayout(this);
        actions.setGravity(Gravity.END);
        Button cancel=new Button(this),save=new Button(this);
        cancel.setText("取消");cancel.setOnClickListener(v->finish());
        save.setText("添加");save.setTextColor(0xff166650);
        save.setOnClickListener(v->{
            String value=title.getText().toString().trim();
            if(value.isEmpty()){title.setError("请输入任务名称");return;}
            long due=ddl?day.atTime(precise.isChecked()?time:LocalTime.MAX)
                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli():0;
            if(ddl&&due<=0){title.setError("请选择有效日期");return;}
            try{Store.add(this,value,due);save.setEnabled(false);finish();}
            catch(JSONException ex){title.setError("保存失败，请打开应用重试");}
        });
        actions.addView(cancel);actions.addView(save);box.addView(actions);
        ScrollView scroll=new ScrollView(this);scroll.addView(box);setContentView(scroll);
        getWindow().setLayout(Math.min(gap*19,getResources().getDisplayMetrics().widthPixels-gap),ViewGroup.LayoutParams.WRAP_CONTENT);
        title.requestFocus();
        this.titleInput=title;this.precision=precise;
    }
    private EditText titleInput;
    private CheckBox precision;
    protected void onSaveInstanceState(Bundle out){
        super.onSaveInstanceState(out);
        out.putString("day",day.toString());out.putString("time",time.toString());
        out.putString("title",titleInput.getText().toString());out.putBoolean("precise",precision.isChecked());
    }
}

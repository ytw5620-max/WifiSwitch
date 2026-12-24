package com.wifiswitch;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import rikka.shizuku.Shizuku;

public class MainActivity extends Activity {
    private static final int GREEN=0xff126b59,TEXT=0xff203832,SUB=0xff657772,BG=0xfff3f7f5;
    private LinearLayout root,section,tasksView; private SharedPreferences prefs;
    private TextView status,nextInfo,permissionInfo;
    private boolean lastExact;
    private final String[] securityValues={"wpa2","wpa3","open","owe"};
    private final String[] securityLabels={"WPA2 / WPA2-Personal","WPA3 / WPA3-Personal","开放网络","OWE（增强开放网络）"};
    private final SharedPreferences.OnSharedPreferenceChangeListener listener=(p,k)->{if("status".equals(k)||"next".equals(k)||"next_id".equals(k))runOnUiThread(this::refresh);};
    private final Shizuku.OnBinderReceivedListener binderListener=()->runOnUiThread(this::refresh);
    private final Shizuku.OnBinderDeadListener deadListener=()->runOnUiThread(this::refresh);
    private final Shizuku.OnRequestPermissionResultListener shizukuListener=(c,r)->runOnUiThread(this::refresh);
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private GradientDrawable shape(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(null,Typeface.BOLD);return t;}
    private LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);return l;}
    private LinearLayout horizontal(){LinearLayout l=new LinearLayout(this);l.setOrientation(0);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private void space(LinearLayout l,int n){l.addView(new View(this),new LinearLayout.LayoutParams(1,dp(n)));}
    private LinearLayout panel(LinearLayout parent){LinearLayout l=vertical();l.setPadding(dp(16),dp(14),dp(16),dp(14));l.setBackground(shape(Color.WHITE,16));parent.addView(l,new LinearLayout.LayoutParams(-1,-2));return l;}
    private void group(String title){section=panel(root);section.addView(text(title,17,TEXT,true));space(section,8);}
    private Button button(LinearLayout l,String title,boolean primary,Runnable action){
        Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextSize(14);b.setTextColor(primary?Color.WHITE:GREEN);b.setBackground(shape(primary?GREEN:0xffe5f1ec,10));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(46));lp.topMargin=dp(8);l.addView(b,lp);b.setOnClickListener(v->action.run());return b;
    }
    private Switch toggle(LinearLayout l,String s,boolean checked){Switch x=new Switch(this);x.setText(s);x.setTextColor(TEXT);x.setTextSize(15);x.setChecked(checked);x.setPadding(0,dp(6),0,dp(6));l.addView(x,new LinearLayout.LayoutParams(-1,-2));return x;}
    @Override public void onCreate(Bundle b){
        super.onCreate(b);prefs=Tick.prefs(this);Task.migrate(this);lastExact=Tick.exact(this);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG);root=vertical();root.setPadding(dp(16),dp(18),dp(16),dp(28));scroll.addView(root);setContentView(scroll);
        root.addView(text("WiFi 定时切换助手",25,TEXT,true));root.addView(text("到点连接 · 不扫描 · 不定位",14,SUB,false));space(root,14);
        group("自动运行");
        Switch master=toggle(section,"定时任务总开关",prefs.getBoolean("master",true));
        master.setOnCheckedChangeListener((v,c)->{prefs.edit().putBoolean("master",c).apply();Tick.schedule(this);refresh();});
        Switch boot=toggle(section,"开机后恢复任务",prefs.getBoolean("boot",true));boot.setOnCheckedChangeListener((v,c)->prefs.edit().putBoolean("boot",c).apply());
        nextInfo=text("",14,GREEN,true);section.addView(nextInfo);space(section,6);status=text("",14,SUB,false);section.addView(status);space(root,12);
        group("定时任务");
        tasksView=vertical();section.addView(tasksView);button(section,"＋ 添加定时任务",true,()->edit(null));space(root,12);
        group("必要权限");
        permissionInfo=text("",14,SUB,false);section.addView(permissionInfo);
        button(section,"允许精确定时（闹钟和提醒）",false,()->{
            if(Build.VERSION.SDK_INT>=31){
                if(Tick.exact(this)){toast("精确定时已授权");return;}
                try{startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));}catch(Exception e){toast("请在系统特殊权限中允许闹钟和提醒");}
            }else toast("系统支持精确定时");
        });
        button(section,"授权 Shizuku",false,()->{try{
            if(!Shizuku.pingBinder()){toast("请先启动 Shizuku");return;}
            if(Shizuku.checkSelfPermission()!=PackageManager.PERMISSION_GRANTED)Shizuku.requestPermission(3);else toast("Shizuku 已授权");
        }catch(Exception e){toast("Shizuku 未启动");}});
        button(section,"允许短时运行通知（可选）",false,()->{if(Build.VERSION.SDK_INT>=33)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},7);else toast("系统无需单独通知授权");});
        button(section,"打开应用系统设置",false,()->startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName()))));
        section.addView(text("请允许小米系统的自启动，并将省电策略设为无限制。手机 WiFi 应保持开启，Shizuku 必须运行。",13,SUB,false));space(root,14);
        root.addView(text("V0.3 · 无定位权限 · 无网络请求 · 仅在任务执行时短时运行",12,SUB,false));
        try{Shizuku.addRequestPermissionResultListener(shizukuListener);Shizuku.addBinderReceivedListenerSticky(binderListener);Shizuku.addBinderDeadListener(deadListener);}catch(Exception ignored){}
        drawTasks();
    }
    @Override public void onResume(){
        super.onResume();prefs.registerOnSharedPreferenceChangeListener(listener);
        boolean current=Tick.exact(this);
        if(current!=lastExact||prefs.getLong("next",0)==0||prefs.getLong("next",0)<System.currentTimeMillis()-15*60_000L){Tick.schedule(this);lastExact=current;}
        refresh();
    }
    @Override public void onPause(){prefs.unregisterOnSharedPreferenceChangeListener(listener);super.onPause();}
    @Override public void onDestroy(){try{Shizuku.removeRequestPermissionResultListener(shizukuListener);Shizuku.removeBinderReceivedListener(binderListener);Shizuku.removeBinderDeadListener(deadListener);}catch(Exception ignored){}super.onDestroy();}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    private void refresh(){
        if(nextInfo==null)return;
        long next=prefs.getLong("next",0);
        String n="暂未安排任务";
        if(!prefs.getBoolean("master",true))n="定时任务已暂停";
        else if(!Tick.exact(this))n="未授予精确定时权限，任务尚未安排";
        else if(next>0){
            Task t=Task.find(this,prefs.getString("next_id",""));
            n="下次："+Instant.ofEpochMilli(next).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("MM-dd HH:mm"))+(t==null?"":" · "+t.ssid);
        }
        nextInfo.setText(n);status.setText(prefs.getString("status","暂无执行记录"));
        if(permissionInfo==null)return;
        String sh;try{sh=!Shizuku.pingBinder()?"未启动":Shizuku.checkSelfPermission()==PackageManager.PERMISSION_GRANTED?"已授权":"未授权";}catch(Exception e){sh="未启动";}
        permissionInfo.setText("精确定时："+(Tick.exact(this)?"已授权":"未授权")+"  |  Shizuku："+sh);
    }
    private void drawTasks(){
        tasksView.removeAllViews();List<Task> list=Task.load(this);
        if(list.isEmpty()){tasksView.addView(text("还没有任务，请添加时间和目标 WiFi。",14,SUB,false));return;}
        for(Task task:list){
            LinearLayout box=vertical();box.setPadding(dp(12),dp(10),dp(12),dp(10));box.setBackground(shape(0xffedf5f0,10));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(8);tasksView.addView(box,p);
            LinearLayout row=horizontal();box.addView(row);
            LinearLayout info=vertical();row.addView(info,new LinearLayout.LayoutParams(0,-2,1));
            info.addView(text(task.time.format(DateTimeFormatter.ofPattern("HH:mm")),23,GREEN,true));info.addView(text(task.ssid,16,TEXT,true));info.addView(text(task.dayText(),13,SUB,false));
            Switch enabled=new Switch(this);enabled.setChecked(task.enabled);enabled.setContentDescription("启用任务 "+task.ssid);row.addView(enabled);
            enabled.setOnCheckedChangeListener((v,c)->{
                List<Task> all=Task.load(this);Task existing=null;for(Task x:all)if(x.id.equals(task.id))existing=x;
                if(existing==null)return;
                if(c&&conflict(existing,all)){toast("同一时间不能安排两个重叠任务");drawTasks();return;}
                existing.enabled=c;save(all);
            });
            LinearLayout actions=horizontal();box.addView(actions);
            for(String name:new String[]{"编辑","立即切换","删除"}){
                TextView action=text(name,14,GREEN,true);action.setGravity(Gravity.CENTER);actions.addView(action,new LinearLayout.LayoutParams(0,dp(42),1));
                action.setOnClickListener(v->{if(name.equals("编辑"))edit(task);else if(name.equals("立即切换"))Tick.run(this,task.id);else new AlertDialog.Builder(this).setTitle("删除任务？").setMessage(task.ssid).setNegativeButton("取消",null).setPositiveButton("删除",(d,w)->{List<Task> all=Task.load(this);all.removeIf(x->x.id.equals(task.id));save(all);}).show();});
            }
        }
    }
    private boolean conflict(Task candidate,List<Task> all){
        for(Task x:all)if(x.enabled&&!x.id.equals(candidate.id)&&Plan.conflict(x.time,x.days,candidate.time,candidate.days))return true;return false;
    }
    private void save(List<Task> list){try{Task.save(this,list);Tick.schedule(this);drawTasks();refresh();}catch(Exception e){toast("保存失败");}}
    private EditText field(LinearLayout l,String label,String val,int type){l.addView(text(label,13,SUB,false));EditText e=new EditText(this);e.setSingleLine();e.setInputType(type);e.setText(val);l.addView(e,new LinearLayout.LayoutParams(-1,dp(52)));space(l,4);return e;}
    private void edit(Task original){
        Task task=original==null?new Task():original;
        ScrollView scrolling=new ScrollView(this);LinearLayout l=vertical();l.setPadding(dp(20),dp(6),dp(20),dp(10));scrolling.addView(l);
        TextView time=text(task.time.format(DateTimeFormatter.ofPattern("HH:mm")),30,GREEN,true);time.setGravity(Gravity.CENTER);time.setPadding(0,dp(12),0,dp(12));time.setBackground(shape(0xffe5f1ec,10));l.addView(time);space(l,10);
        time.setOnClickListener(v->{LocalTime t=LocalTime.parse(time.getText());new TimePickerDialog(this,(p,h,m)->time.setText(String.format(Locale.ROOT,"%02d:%02d",h,m)),t.getHour(),t.getMinute(),true).show();});
        EditText ssid=field(l,"目标 WiFi 名称（SSID）",task.ssid,InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        l.addView(text("安全类型",13,SUB,false));Spinner sec=new Spinner(this);sec.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,securityLabels));for(int i=0;i<securityValues.length;i++)if(securityValues[i].equals(task.security))sec.setSelection(i);l.addView(sec,new LinearLayout.LayoutParams(-1,dp(46)));
        String stored="";try{stored=Secrets.decode(task.secret);}catch(Exception ignored){}
        EditText pass=field(l,"WiFi 密码（开放网络留空）",stored,InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        l.addView(text("重复日期",13,SUB,false));LinearLayout dayRow=horizontal();l.addView(dayRow);
        CheckBox[] days=new CheckBox[7];String[] names={"一","二","三","四","五","六","日"};
        for(int i=0;i<7;i++){CheckBox c=new CheckBox(this);c.setText(names[i]);c.setButtonDrawable(null);c.setGravity(Gravity.CENTER);c.setPadding(0,0,0,0);c.setChecked((task.days&(1<<i))!=0);c.setTextColor(GREEN);c.setBackground(shape(c.isChecked()?0xffcce9dc:0xffedf5f0,8));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(42),1);p.setMargins(dp(2),dp(4),dp(2),dp(4));dayRow.addView(c,p);c.setOnCheckedChangeListener((v,b)->c.setBackground(shape(b?0xffcce9dc:0xffedf5f0,8)));days[i]=c;}
        Switch enabled=toggle(l,"启用此任务",task.enabled);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(original==null?"添加定时任务":"编辑定时任务").setView(scrolling).setNegativeButton("取消",null).setPositiveButton("保存",null).create();
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            try{
                Task updated=new Task();updated.id=task.id;updated.time=LocalTime.parse(time.getText());updated.ssid=ssid.getText().toString();updated.security=securityValues[sec.getSelectedItemPosition()];updated.enabled=enabled.isChecked();updated.days=0;
                for(int i=0;i<7;i++)if(days[i].isChecked())updated.days|=1<<i;
                if(updated.ssid.trim().isEmpty()||updated.ssid.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>32||updated.days==0){toast("请填写有效 WiFi 名称，并至少选择一天");return;}
                String password=pass.getText().toString();
                if((updated.security.equals("wpa2")||updated.security.equals("wpa3"))&&password.isEmpty()){toast("请输入密码");return;}
                updated.secret=Secrets.encode(updated.security.equals("open")||updated.security.equals("owe")?"":password);
                List<Task> all=Task.load(this);if(updated.enabled&&conflict(updated,all)){toast("同一时刻存在重复任务");return;}
                all.removeIf(x->x.id.equals(updated.id));all.add(updated);save(all);dialog.dismiss();
            }catch(Exception e){toast("保存失败，请检查密码或设备加密");}
        }));
        dialog.show();
    }
}

package com.wifiswitch;
import android.app.*;
import android.content.*;
import android.os.Build;
import java.time.*;
import java.time.format.DateTimeFormatter;

public class Tick extends BroadcastReceiver {
    static final String ALARM="com.wifiswitch.TASK_ALARM";
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("settings",0);}
    static boolean exact(Context c){return Build.VERSION.SDK_INT<31||c.getSystemService(AlarmManager.class).canScheduleExactAlarms();}
    static void log(Context c,String s){prefs(c).edit().putString("status",LocalDateTime.now().format(DateTimeFormatter.ofPattern("MM-dd HH:mm:ss"))+"  "+s).apply();}
    static PendingIntent pending(Context c,String action,int code, int flags, String id,long time){
        return PendingIntent.getBroadcast(c,code,new Intent(c,Tick.class).setAction(action).putExtra("id",id).putExtra("at",time),PendingIntent.FLAG_IMMUTABLE|flags);
    }
    static void schedule(Context c){
        AlarmManager am=c.getSystemService(AlarmManager.class);
        PendingIntent old=pending(c,"com.wifiswitch.ALARM",1,PendingIntent.FLAG_NO_CREATE,"",0);
        if(old!=null){am.cancel(old);old.cancel();}
        PendingIntent existing=pending(c,ALARM,3,PendingIntent.FLAG_NO_CREATE,"",0);
        if(existing!=null){am.cancel(existing);existing.cancel();}
        SharedPreferences p=prefs(c);
        p.edit().remove("next").remove("next_id").apply();
        if(!exact(c)||!p.getBoolean("master",true))return;
        ZonedDateTime now=ZonedDateTime.now();
        Task chosen=null;ZonedDateTime best=null;
        for(Task t:Task.load(c)){
            if(!t.enabled||t.days==0)continue;
            ZonedDateTime n=Plan.next(t.time,t.days,now);
            if(n!=null&&(best==null||n.isBefore(best))){best=n;chosen=t;}
        }
        if(chosen==null)return;
        long at=best.toInstant().toEpochMilli();
        try{
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pending(c,ALARM,3,PendingIntent.FLAG_UPDATE_CURRENT,chosen.id,at));
            p.edit().putString("next_id",chosen.id).putLong("next",at).apply();
        }catch(SecurityException e){log(c,"请授予精确定时权限");}
    }
    static void run(Context c,String id){
        try{c.startForegroundService(new Intent(c,SwitchService.class).putExtra("id",id));}
        catch(Exception e){log(c,"系统未允许后台启动任务，请检查自启动、省电和精确定时权限");}
    }
    @Override public void onReceive(Context c,Intent i){
        Task.migrate(c);
        SharedPreferences p=prefs(c);
        if(ALARM.equals(i.getAction())){
            String id=i.getStringExtra("id");long at=i.getLongExtra("at",0L);long now=System.currentTimeMillis();
            boolean valid=id!=null&&id.equals(p.getString("next_id",""))&&at==p.getLong("next",0)&&p.getBoolean("master",true);
            Task task=valid?Task.find(c,id):null;
            if(valid&&task!=null&&task.enabled){
                if(Plan.due(at,now))run(c,id);
                else log(c,"任务已超过15分钟，跳过: "+task.ssid);
            }
            schedule(c);
        }else if(Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())&&!p.getBoolean("boot",true)){
            p.edit().remove("next").remove("next_id").apply();
        }else schedule(c);
    }
}

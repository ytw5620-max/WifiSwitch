package com.wifiswitch;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.os.*;
import rikka.shizuku.Shizuku;

public final class SwitchService extends Service {
    private final Handler h=new Handler(Looper.getMainLooper());
    private Task task;
    private ServiceConnection conn;
    private Shizuku.UserServiceArgs args;
    private PowerManager.WakeLock wake;
    private volatile boolean stopped;
    private int generation;
    @Override public IBinder onBind(Intent i){return null;}
    @Override public int onStartCommand(Intent i,int flags,int startId){
        NotificationManager nm=getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("switching","定时切换",NotificationManager.IMPORTANCE_LOW));
        Notification note=new Notification.Builder(this,"switching").setSmallIcon(android.R.drawable.stat_sys_upload).setContentTitle("正在执行 WiFi 定时切换").setContentText("完成后自动退出").setOngoing(true).build();
        try{
            if(Build.VERSION.SDK_INT>=34)startForeground(21,note,ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE);
            else startForeground(21,note);
        }catch(Exception e){Tick.log(this,"无法启动短时后台服务");stopSelf();return START_NOT_STICKY;}
        if(task!=null&&!stopped){Tick.log(this,"已有切换任务正在执行，本次跳过");return START_NOT_STICKY;}
        task=i==null?null:Task.find(this,i.getStringExtra("id"));
        if(task==null){stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();return START_NOT_STICKY;}
        stopped=false;int token=++generation;
        try{wake=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"wifiswitch:scheduled");wake.acquire(50_000L);}catch(Exception ignored){}
        Tick.log(this,"开始切换："+task.ssid);
        h.postDelayed(()->{if(alive(token))finish("执行超时");},42000L);
        waitForBinder(token,0);
        return START_NOT_STICKY;
    }
    private boolean alive(int token){return !stopped&&task!=null&&generation==token;}
    private void waitForBinder(int token,int attempt){
        if(!alive(token))return;
        try{
            if(!Shizuku.pingBinder()){
                if(attempt<12){h.postDelayed(()->waitForBinder(token,attempt+1),500);return;}
                finish("Shizuku 未启动，请先启动服务");return;
            }
            if(Shizuku.checkSelfPermission()!=PackageManager.PERMISSION_GRANTED){finish("尚未授权 Shizuku");return;}
            args=new Shizuku.UserServiceArgs(new ComponentName(this,Shell.class)).daemon(false).processNameSuffix("shell").version(3);
            conn=new ServiceConnection(){
                @Override public void onServiceDisconnected(ComponentName n){}
                @Override public void onServiceConnected(ComponentName n,IBinder b){
                    if(!alive(token))return;
                    Task target=task;
                    new Thread(()->execute(token,target,IShell.Stub.asInterface(b)),"scheduled-wifi").start();
                }
            };
            Shizuku.bindUserService(args,conn);
        }catch(Exception e){finish("无法绑定 Shizuku");}
    }
    private void execute(int token,Task target,IShell shell){
        String result="执行失败";
        try{
            String current=shell.status(target.ssid);
            if(!alive(token))return;
            if("connected".equals(current))result="已连接目标 WiFi，无需切换";
            else if("disabled".equals(current))result="WiFi 未开启，请先打开手机 WiFi";
            else {
                String pass=Secrets.decode(target.secret);
                if(!alive(token))return;
                String response=shell.connect(target.ssid,target.security,pass);
                if(!"submitted".equals(response))result="系统拒绝连接请求，请检查密码、安全类型或 Shizuku";
                else {
                    result="切换已请求，未能确认连接（目标可能不在范围内）";
                    for(int k=0;k<7&&alive(token);k++){
                        SystemClock.sleep(1300);
                        if("connected".equals(shell.status(target.ssid))){result="切换成功：已连接目标 WiFi";break;}
                    }
                }
            }
        }catch(Exception ignored){result="执行异常，请检查 Shizuku 或重新保存密码";}
        String finalResult=result;
        h.post(()->{if(alive(token))finish(finalResult);});
    }
    private void finish(String s){
        if(stopped)return;
        Tick.log(this,s+(task==null?"":" · "+task.ssid));
        cleanup();stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();
    }
    private void cleanup(){
        stopped=true;generation++;h.removeCallbacksAndMessages(null);
        if(conn!=null){try{Shizuku.unbindUserService(args,conn,true);}catch(Exception ignored){}conn=null;}
        if(wake!=null){try{if(wake.isHeld())wake.release();}catch(Exception ignored){}wake=null;}
        task=null;
    }
    @Override public void onTimeout(int startId){finish("系统停止超时任务");}
    @Override public void onDestroy(){cleanup();super.onDestroy();}
}

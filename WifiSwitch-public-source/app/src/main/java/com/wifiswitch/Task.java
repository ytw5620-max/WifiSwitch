package com.wifiswitch;
import android.content.*;
import org.json.*;
import java.time.*;
import java.util.*;

final class Task {
    String id=UUID.randomUUID().toString(), ssid="", security="wpa2", secret="";
    LocalTime time=LocalTime.of(8,0);
    int days=127; boolean enabled=true;
    JSONObject toJson() throws JSONException {
        return new JSONObject().put("id",id).put("ssid",ssid).put("security",security).put("secret",secret).put("time",time.toString()).put("days",days).put("enabled",enabled);
    }
    static Task from(JSONObject o) throws JSONException {
        Task t=new Task();t.id=o.getString("id");t.ssid=o.getString("ssid");t.security=o.getString("security");t.secret=o.optString("secret");t.time=LocalTime.parse(o.getString("time"));t.days=o.getInt("days");t.enabled=o.optBoolean("enabled",true);return t;
    }
    static List<Task> load(Context c){
        List<Task> out=new ArrayList<>();
        try{JSONArray a=new JSONArray(Tick.prefs(c).getString("tasks","[]"));for(int i=0;i<a.length();i++)out.add(from(a.getJSONObject(i)));}catch(Exception ignored){}
        out.sort(Comparator.comparing(t->t.time));return out;
    }
    static Task find(Context c,String id){for(Task t:load(c))if(t.id.equals(id))return t;return null;}
    static void save(Context c,List<Task> list) throws JSONException {
        JSONArray a=new JSONArray();for(Task t:list)a.put(t.toJson());Tick.prefs(c).edit().putString("tasks",a.toString()).commit();
    }
    static void migrate(Context c){
        SharedPreferences p=Tick.prefs(c);if(p.contains("tasks"))return;
        List<Task> list=new ArrayList<>();
        try{
            String ssid=p.getString("ssid","");
            if(!ssid.isEmpty()){
                Task t=new Task(); t.ssid=ssid;t.security=p.getString("security","wpa2");
                t.secret=p.contains("secret")?p.getString("secret",""):Secrets.encode(p.getString("password",""));
                t.time=LocalTime.parse(p.getString("start","08:00"));t.days=p.getInt("days",127);t.enabled=false;list.add(t);
            }
            save(c,list);
            p.edit().remove("password").remove("secret").remove("ssid").remove("enabled").remove("status").remove("next").apply();
        }catch(Exception ignored){}
    }
    String dayText(){
        if(days==127)return "每天";
        if(days==31)return "工作日";
        StringBuilder s=new StringBuilder("周");
        String[] a={"一","二","三","四","五","六","日"};
        for(int i=0;i<7;i++)if((days&(1<<i))!=0)s.append(a[i]);
        return s.toString();
    }
}

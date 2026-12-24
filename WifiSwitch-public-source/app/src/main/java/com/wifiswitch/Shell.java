package com.wifiswitch;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.nio.charset.StandardCharsets;

public class Shell extends IShell.Stub {
    public Shell() {}
    public void destroy(){System.exit(0);}
    private String command(String... arguments) throws Exception{
        ArrayList<String> cmd=new ArrayList<>(Arrays.asList("/system/bin/cmd","wifi"));cmd.addAll(Arrays.asList(arguments));
        Process proc=new ProcessBuilder(cmd).redirectErrorStream(true).start();
        try{
            if(!proc.waitFor(5,TimeUnit.SECONDS))throw new Exception("timeout");
            java.io.ByteArrayOutputStream data=new java.io.ByteArrayOutputStream();
            byte[] buffer=new byte[1024];int n;while((n=proc.getInputStream().read(buffer))!=-1)data.write(buffer,0,n);
            if(proc.exitValue()!=0)throw new Exception("exit");
            return new String(data.toByteArray(),StandardCharsets.UTF_8);
        }finally{if(proc.isAlive())proc.destroyForcibly();}
    }
    public String status(String ssid){
        try{
            String output=command("status");
            for(String raw:output.split("\\r?\\n")){
                String line=raw.trim();
                if(line.equals("Wifi is disabled"))return "disabled";
                if(line.startsWith("Wifi is connected to ")){
                    String name=line.substring("Wifi is connected to ".length());
                    if(name.length()>=2&&name.startsWith("\"")&&name.endsWith("\""))name=name.substring(1,name.length()-1);
                    if(ssid.equals(name))return "connected";
                }
            }
            return "other";
        }catch(Exception e){return "unknown";}
    }
    public String connect(String ssid,String security,String password){
        try{
            if(!Arrays.asList("open","owe","wpa2","wpa3").contains(security))return "invalid";
            StringBuilder hex=new StringBuilder();
            for(byte b:ssid.getBytes(StandardCharsets.UTF_8))hex.append(String.format(Locale.ROOT,"%02x",b&255));
            ArrayList<String> a=new ArrayList<>(Arrays.asList("connect-network",hex.toString(),security));
            if(security.equals("wpa2")||security.equals("wpa3"))a.add(password);
            a.add("-x");
            String output=command(a.toArray(new String[0])).toLowerCase(Locale.ROOT);
            return !output.contains("failed")&&!output.contains("exception")&&!output.contains("error")?"submitted":"rejected";
        }catch(Exception e){return "error";}
    }
}

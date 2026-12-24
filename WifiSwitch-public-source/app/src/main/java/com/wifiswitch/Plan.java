package com.wifiswitch;
import java.time.*;

public final class Plan {
    private Plan(){}
    static ZonedDateTime next(LocalTime time,int days,ZonedDateTime now) {
        for(int i=0;i<=7;i++){
            LocalDate d=now.toLocalDate().plusDays(i);
            if((days&(1<<(d.getDayOfWeek().getValue()-1)))==0)continue;
            ZonedDateTime at=d.atTime(time).atZone(now.getZone());
            if(at.isAfter(now))return at;
        }
        return null;
    }
    static boolean conflict(LocalTime a, int daysA, LocalTime b, int daysB){ return a.equals(b)&&(daysA&daysB)!=0; }
    static boolean due(long scheduled,long now){return now>=scheduled-1000&&now-scheduled<=15*60_000L;}
}

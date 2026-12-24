package com.wifiswitch;
import java.time.*;
public class PlanTest{
    private static int n;
    private static ZonedDateTime z(String t){return LocalDateTime.parse(t).atZone(ZoneId.of("Asia/Shanghai"));}
    private static void ok(boolean b){n++;if(!b)throw new AssertionError("assertion "+n);}
    public static void main(String[] args){
        LocalTime t=LocalTime.of(8,30);
        ok(Plan.next(t,127,z("2026-12-21T08:29:59")).equals(z("2026-12-21T08:30")));
        ok(Plan.next(t,127,z("2026-12-21T08:30")).equals(z("2026-12-22T08:30")));
        ok(Plan.next(t,31,z("2026-12-25T08:31")).equals(z("2026-12-28T08:30")));
        ok(Plan.next(t,1,z("2026-12-21T09:00")).equals(z("2026-12-28T08:30")));
        ok(Plan.next(t,64,z("2026-12-26T23:59")).equals(z("2026-12-27T08:30")));
        ok(Plan.next(t,0,z("2026-12-21T00:00"))==null);
        ok(Plan.conflict(t,1,t,3));ok(!Plan.conflict(t,1,t,2));
        ok(!Plan.conflict(t,1,LocalTime.NOON,1));
        ok(Plan.due(100000,100000));ok(Plan.due(100000,99900));
        ok(!Plan.due(100000,98000));ok(Plan.due(100000,100000+900000));ok(!Plan.due(100000,100000+900001));
        ok(Plan.next(LocalTime.MIDNIGHT,127,z("2026-12-31T23:59:59")).equals(z("2027-01-01T00:00")));
        System.out.println("PASS "+n+" plan assertions");
    }
}

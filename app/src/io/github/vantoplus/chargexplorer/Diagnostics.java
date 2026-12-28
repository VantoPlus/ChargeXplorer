// Copyright (c) 2026 VantoPlus
// SPDX-License-Identifier: MIT
package io.github.vantoplus.chargexplorer;

import java.io.*;
import java.time.Instant;
import java.util.*;

final class Diagnostics {
    private final Deque<String> polls=new ArrayDeque<>(), events=new ArrayDeque<>(), errors=new ArrayDeque<>();
    String plan="not observed";
    private static void add(Deque<String> queue,String value){
        if(queue.size()==30) queue.removeFirst();
        queue.addLast(Instant.now()+" "+value);
    }
    void poll(String route,Map<String,String> data,String raw){
        add(polls,route+" "+data+"\n  FID/hex "+raw);
    }
    void fail(String reason){add(errors,reason);}
    void init(String info){add(events,info);}
    private static void lines(StringBuilder b,Deque<String> values){
        if(values.isEmpty()) b.append("—\n");
        for(String s:values) b.append(s).append('\n');
    }
    String snapshot(String meta,String result,Map<String,?> prefs){
        StringBuilder b=new StringBuilder("ChargeXplorer diagnostics UTC ").append(Instant.now())
            .append("\n[Settings]\n").append(meta).append("\nExport probe: ").append(result).append('\n');
        for(String k:"model nominal dc log.amps log.volts log.phases dc.amps dc.volts filter fastest depart hours soc soh target volts phases pf limit ampSteps loss delaySteps".split(" ")){
            Object v=prefs.get(k);
            if(v!=null) b.append(k).append('=').append(numeric(v.toString())).append(' ');
        }
        b.append("\n[Plan] last calculation\n").append(plan)
            .append("\n[ADB] last 30 polls, UTC. Hex = raw Parcel word, missing values omitted\n");
        lines(b,polls);
        b.append("[ADB errors] last 30 events\n");lines(b,errors);
        b.append("[ADB init]\n");
        lines(b,events);
        return b.toString();
    }
    static String numeric(String v){
        return v.matches("(?:[0-9., +;:/\\-]*|true|false|AC|DC|All)")?v:"[invalid]";
    }
    static void journal(Writer w,List<Journal.Session> list)throws IOException{
        w.write("[Charge / History] sessions="+list.size()+" newest first, including active\n");
        for(Journal.Session s:list){
            w.write("session="+s.first().time+" active="+!s.complete()+" counterReset="+s.counterReset()
                +" counterDelta_kWh="+s.counterDelta()+" counterLoss_kWh="+s.counterLoss()+"\n");
            Journal.export(s,w);
        }
        w.write("[Insights] NaN = unavailable. Loss estimates by session are above.\n");
        for(String mode:new String[]{"AC","DC"}){
            int count=0,completed=0;
            double total=0;
            for(Journal.Session s:list) if(s.complete() && mode.equals(s.setup.mode)){
                completed++;
                double loss=s.lossPercent();
                if(loss>=0 && loss<=100){total+=loss;count++;}
            }
            w.write(mode+" completed="+completed+" withLoss="+count+" meanLoss_pct="+(count==0?"—":Double.toString(total/count))+"\n");
        }
    }
}

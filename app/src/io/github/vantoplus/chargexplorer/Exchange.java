// Copyright (c) 2026 VantoPlus
// SPDX-License-Identifier: MIT
package io.github.vantoplus.chargexplorer;

import java.io.*;
import java.time.*;
import java.util.*;
import static io.github.vantoplus.chargexplorer.Journal.*;

final class Exchange {
    static final double NA=Double.NaN;
    static final String HEADER="start,end,type,soc_start,soc_end,soh,nominal_kwh,meter_start,meter_end,station_kwh,battery_start,battery_end,rate,currency,paid";
    static final String EXAMPLE="2026-01-15T18:00:00Z,2026-01-15T21:00:00Z,DC_HOME,20,80,98,72.9,12500,12550,45,13.5,56.7,0.25,BYN,";
    static final String HELP=HEADER+"\n"+EXAMPLE+"\n\nAC_HOME · AC_PUBLIC · DC_HOME · DC_PUBLIC\nUTF-8 · CSV (, / ;) · ISO 8601 · kWh · %";
    static final String SAMPLE="time,soc,soh,min_c,mean_c,max_c,outside_c,km,total_kwh,counter_kwh,battery_kwh";
    static final String EXTRA="phases,volts,amps,grid_kwh,estimated,tariff,station_loss_kwh,station_loss_pct,vehicle_auto_kwh,vehicle_auto_pct,vehicle_soc_kwh,vehicle_soc_pct,total_auto_kwh,total_auto_pct,total_soc_kwh,total_soc_pct,cost,source";
    static double[] values(Sample p){return new double[]{p.soc,p.soh,p.min,p.mean,p.max,p.outside,p.odo,p.total,p.session,p.remaining};}
    static Sample sample(long t,double[] a,Source src,boolean adb){
        return new Sample(t,a[0],a[1],a[2],a[3],a[4],a[5],a[6],src,a[7],a[8],a[9],adb);
    }
    static void write(DataOutputStream d,Session s)throws IOException{
        Setup x=s.setup;
        d.writeByte(x.site);d.writeByte(x.mode.equals("AC")&&x.site==2?1:x.phases);d.writeDouble(x.nominal);d.writeDouble(x.volts);d.writeDouble(x.amps);
        d.writeDouble(x.meterStart);d.writeDouble(s.meterKwh);d.writeDouble(s.station);s.tariff.write(d);
        d.writeInt(s.points.size());
        for(Sample p:s.points){
            d.writeLong(p.time);d.writeByte(p.source.ordinal());d.writeBoolean(p.adbCounter);
            for(double v:values(p))d.writeDouble(v);
        }
    }
    static Session read(DataInputStream d,File file)throws IOException{
        int site=d.readUnsignedByte(),ph=d.readUnsignedByte();
        Setup x=new Setup(ph==0?"DC":"AC",d.readDouble(),ph,d.readDouble(),d.readDouble(),d.readDouble(),site);
        double grid=d.readDouble(),station=d.readDouble();
        Tariff tariff=Tariff.read(d);
        int n=d.readInt();
        if(n<2||n>90000||grid<=0||Double.isInfinite(grid)||site==2&&Double.isFinite(grid))throw new IOException("session");
        List<Sample> ps=new ArrayList<>();
        long last=-1;
        for(int i=0;i<n;i++){
            long time=d.readLong();int src=d.readUnsignedByte();boolean adb=d.readBoolean();
            if(time<=last||src>2)throw new IOException("time/source");
            last=time;double[] a=new double[10];
            for(int j=0;j<a.length;j++)a[j]=d.readDouble();
            ps.add(sample(time,a,Source.values()[src],adb));
        }
        return new Session(file,x,ps,true,grid,tariff,station);
    }
    static String type(Setup x){return x.mode+(x.site==1?"_HOME":x.site==2?"_PUBLIC":"");}
    static String stamp(long t){return Instant.ofEpochMilli(t).toString();}
    static String num(double x){return Double.isFinite(x)?java.math.BigDecimal.valueOf(x).stripTrailingZeros().toPlainString():"";}
    static void export(List<Session> list,Writer out)throws IOException{
        out.write(HEADER+","+EXTRA+",start_"+SAMPLE.replace(",",",start_")+",end_"+SAMPLE.replace(",",",end_")+",intermediate\n");
        for(Session s:list){
            if(!s.complete())continue;
            Setup x=s.setup;Tariff t=s.tariff;
            StringBuilder b=new StringBuilder();
            b.append(stamp(s.first().time)).append(',').append(stamp(s.last().time)).append(',').append(type(x));
            for(double v:new double[]{s.first().soc,s.last().soc,s.health(),x.nominal,x.meterStart,s.meterEnd(),s.station,s.first().remaining,s.last().remaining,t.rate})b.append(',').append(num(v));
            b.append(',').append(t.currency).append(',').append(num(t.paid)).append(',').append(x.phases==0?"":x.phases).append(',').append(num(x.volts)).append(',').append(num(x.amps)).append(',').append(num(s.meterKwh)).append(',').append(t.estimatedMeter).append(',').append(t.type);
            for(int stage:new int[]{2,1,0})for(boolean soc:new boolean[]{false,true}){
                if(stage==2&&soc)continue;
                b.append(',').append(num(s.loss(stage,soc))).append(',').append(num(s.pct(stage,soc)));
            }
            b.append(',').append(num(s.cost())).append(',').append(s.last().source);
            for(Sample p:Arrays.asList(s.first(),s.last()))b.append(',').append(point(p,","));
            b.append(',');
            for(int i=1;i<s.points.size()-1;i++){
                if(i>1)b.append('|');
                b.append(point(s.points.get(i),"/"));
            }
            out.write(b+"\n");
        }
    }
    static String point(Sample p,String sep){
        StringBuilder b=new StringBuilder(stamp(p.time));
        for(double x:values(p))b.append(sep).append(num(x));
        return b.toString();
    }
    static long time(String v){
        try{return Instant.parse(v).toEpochMilli();}
        catch(DateTimeException e){
            LocalDateTime t=LocalDateTime.parse(v.replace(' ','T'));
            ZoneId z=ZoneId.systemDefault();
            if(z.getRules().getValidOffsets(t).size()!=1)throw e;
            return t.atZone(z).toInstant().toEpochMilli();
        }
    }
    static double number(String v){
        v=v.trim().replace("\u202f","").replace("\u00a0","").replace(" ","");
        return v.isEmpty()?NA:Planner.number(v);
    }
    static void ranges(Sample p){
        if(p.odo>3000000||p.outside< -70||p.outside>70||p.min< -60||p.max>120||p.min>120||p.max< -60||p.mean< -60||p.mean>120)throw new IllegalArgumentException("°C / km");
    }
    static double power(double raw){
        if(raw<0.5||raw>33000||raw>33&&raw<500)throw new IllegalArgumentException("W");
        return raw<=33?raw*1000:raw;
    }
    static void electrical(Setup x){
        if(x.mode.equals("AC")&&(x.volts<80||x.volts>300||x.amps<0.1||x.amps>150))throw new IllegalArgumentException("V / A");
        if(x.mode.equals("AC")&&Double.isFinite(x.volts*x.amps)) {
            double w=x.phases*x.volts*x.amps;
            if(w<499.999999||w>33000.000001)throw new IllegalArgumentException("W");
        }
    }
    static List<String> split(String line,char sep){
        List<String> cols=new ArrayList<>();StringBuilder b=new StringBuilder();boolean quoted=false;
        for(int i=0;i<line.length();i++){
            char c=line.charAt(i);
            if(c=='"'){
                if(quoted&&i+1<line.length()&&line.charAt(i+1)=='"'){b.append(c);i++;}
                else quoted=!quoted;
            }else if(c==sep&&!quoted){cols.add(b.toString().trim());b.setLength(0);}
            else b.append(c);
        }
        if(quoted)throw new IllegalArgumentException("CSV");
        cols.add(b.toString().trim());return cols;
    }
    private final Map<String,String> data=new HashMap<>();
    String get(String k){return data.getOrDefault(k,"");}
    double n(String k){return number(get(k));}
    Sample endpoint(String key){
        double[] a=new double[10];int i=0;
        for(String k:SAMPLE.substring(5).split(","))a[i++]=n(key+"_"+k);
        a[0]=n("soc_"+key);a[9]=n("battery_"+key);
        if(!data.containsKey(key+"_soh"))a[1]=n("soh");
        return sample(time(get(key)),a,Source.MANUAL,false);
    }
    Session parse(){
        String kind=get("type");
        if(!kind.matches("(AC|DC)(_(PUBLIC|HOME))?"))throw new IllegalArgumentException("type");
        int site=kind.endsWith("HOME")?1:kind.endsWith("PUBLIC")?2:0;
        double ph=n("phases");
        if(Double.isNaN(ph))ph=kind.startsWith("AC")?1:0;
        if(ph!=(int)ph)throw new IllegalArgumentException("phases");
        Setup x=new Setup(kind.substring(0,2),n("nominal_kwh"),(int)ph,n("volts"),n("amps"),n("meter_start"),site);
        if(site==2&&(Double.isFinite(x.volts)||Double.isFinite(x.amps)))throw new IllegalArgumentException("volts / amps");
        electrical(x);
        String tariff=get("tariff");
        boolean estimate=Boolean.parseBoolean(get("estimated"));
        Tariff t=new Tariff(tariff.isEmpty()?get("rate").isEmpty()?Tariff.Type.NONE:Tariff.Type.OWN:Tariff.Type.valueOf(tariff),n("rate"),n("paid"),estimate,get("currency"));
        double grid=n("grid_kwh"),station=n("station_kwh");
        if(!get("meter_end").isEmpty()){
            if(!Double.isFinite(x.meterStart))throw new IllegalArgumentException("meter_start");
            grid=difference(x.meterStart,n("meter_end"));
        }
        if(grid<=0||site==2&&Double.isFinite(grid))throw new IllegalArgumentException("grid_kwh");
        if(site==2&&Double.isNaN(station)&&t.rate>0&&t.paid>0){station=t.inferredKwh();t=t.withEstimate(true);}
        List<Sample> points=new ArrayList<>();points.add(endpoint("start"));
        if(!get("intermediate").isEmpty())for(String row:get("intermediate").split("[|]")){
            String[] cells=row.split("/",-1);
            if(cells.length!=11)throw new IllegalArgumentException("intermediate");
            double[] a=new double[10];for(int i=0;i<10;i++)a[i]=number(cells[i+1]);
            points.add(sample(time(cells[0]),a,Source.MANUAL,false));
        }
        points.add(endpoint("end"));long previous=-1;
        for(Sample p:points){ranges(p);if(p.time<=previous||p.time>System.currentTimeMillis())throw new IllegalArgumentException("time");previous=p.time;}
        return new Session(null,x,points,true,grid,t,station);
    }
    final List<Session> rows=new ArrayList<>();
    int duplicates;
    void load(Reader source,List<Session> known)throws IOException{
        BufferedReader r=new BufferedReader(source);
        String line=r.readLine();
        if(line==null)throw new IOException("CSV");
        line=line.replace("\ufeff","");char sep=line.contains(";")?';':',';
        List<String> keys=split(line,sep);
        if(!keys.containsAll(Arrays.asList("start","end","type","soc_start","soc_end"))||new HashSet<>(keys).size()!=keys.size())throw new IOException("CSV: start,end,type,soc_start,soc_end");
        TreeMap<Long,Long> times=new TreeMap<>();
        for(Session s:known)times.put(s.first().time,s.complete()?s.last().time:Long.MAX_VALUE);
        int pos=1;
        while((line=r.readLine())!=null){
            pos++;if(line.trim().isEmpty())continue;
            try{
                if(pos>10001||line.length()>524288)throw new IllegalArgumentException("limit");
                List<String> values=split(line,sep);
                if(values.size()!=keys.size())throw new IllegalArgumentException("CSV");
                data.clear();for(int i=0;i<keys.size();i++)data.put(keys.get(i),values.get(i));
                Session s=parse();
                long a=s.first().time,b=s.last().time;
                if(Long.valueOf(b).equals(times.get(a))){duplicates++;continue;}
                Map.Entry<Long,Long> before=times.lowerEntry(b);
                if(before!=null&&before.getValue()>a)throw new IllegalArgumentException("overlap");
                times.put(a,b);rows.add(s);
            }catch(RuntimeException e){throw new IOException("CSV #"+pos+" · "+e.getMessage(),e);}
        }
    }
}

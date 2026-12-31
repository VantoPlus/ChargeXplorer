package io.github.vantoplus.chargexplorer;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
import static io.github.vantoplus.chargexplorer.Journal.*;

public class ExchangeTest {
    public static void main(String[] args)throws Exception{
        File dir=Files.createTempDirectory("cx").toFile();
        Journal j=new Journal(dir,"a");
        String input=Exchange.HEADER+"\n"+Exchange.EXAMPLE+"\n";
        Exchange x=new Exchange();
        x.load(new StringReader(input+Exchange.EXAMPLE),j.history());
        assert x.duplicates==1 && x.rows.size()==1;
        Session s=j.commit(null,x.rows);
        assert s.full() && s.pct(2,false)==10 && Math.abs(s.pct(1,false)-4)<1e-6;
        assert Math.abs(s.pct(0,true)-14.2696)<1e-5 && s.cost()==12.5;
        StringWriter w=new StringWriter();Exchange.export(j.history(),w);
        Exchange q=new Exchange();q.load(new StringReader(w.toString()),Collections.emptyList());
        assert q.rows.get(0).full();
        j.commit(s,q.rows);
        j=new Journal(dir,"a");
        assert j.history().size()==1&&j.history().get(0).original!=null;
        try{j.commit(null,x.rows);throw new AssertionError();}catch(IllegalArgumentException expected){}
        for(double v:new double[]{0.4,33.1,499,33001})try{Exchange.power(v);throw new AssertionError();}catch(IllegalArgumentException expected){}
        assert Exchange.power(33)==33000&&Exchange.power(.5)==500&&Exchange.power(500)==500;
        j.start(new Setup("DC",72.9,0,Double.NaN,Double.NaN,Double.NaN,2),new Sample(1,20,98,1,2,3,4,5));
        j.finishSplit(new Sample(2,80,98,1,2,3,4,5),Double.NaN,Tariff.NONE,45);
        Session pub=new Journal(dir,"a").history().get(1);
        assert pub.station==45&&Double.isNaN(pub.pct(0,true))&&pub.pct(1,true)>4;
        Exchange ac=new Exchange();
        String header="start;end;type;soc_start;soc_end;paid;rate;currency\n";
        ac.load(new StringReader(header+"2026-01-01T10:00:00Z;2026-01-01T12:00:00Z;AC_PUBLIC;30;50;6;0.3;BYN"),j.history());
        j.commit(null,ac.rows);
        Session a=new Journal(dir,"a").history().get(1);
        assert a.setup.mode.equals("AC")&&a.setup.phases==0&&a.station==20&&Double.isNaN(a.meterKwh)&&a.tariff.estimatedMeter;
        for(String bad:new String[]{"31;50","105;80"})try{
            new Exchange().load(new StringReader(header+"2026-01-01T11:00:00Z;2026-01-01T13:00:00Z;AC_PUBLIC;"+bad+";;;"),j.history());
            throw new AssertionError();
        }catch(IOException expected){assert expected.getMessage().contains("#2");}
        System.out.println("PASS split, CSV, recovery, dedup, correction and power");
    }
}

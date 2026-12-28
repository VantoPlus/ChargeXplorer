package io.github.vantoplus.chargexplorer;
import java.nio.file.Files;
import java.io.File;
import static java.lang.Double.NaN;
class SessionTest {
    static Journal.Sample sample(int time,int soc,double remaining) {
        return new Journal.Sample(time,soc,90,NaN,NaN,NaN,NaN,NaN,Journal.Source.VEHICLE,NaN,NaN,remaining,false);
    }
    public static void main(String[] args)throws Exception{
        File dir=Files.createTempDirectory("cx33").toFile();
        double[][] cycles={{120.125,150.125,150.125},{0,30,30},{0,31,NaN},{0,32,NaN},{32,64,64}};
        int i=1;
        for(double[] cycle:cycles){
            Journal j=new Journal(dir,"leo");
            j.start(new Journal.Setup("AC",60,1,230,16,cycle[0]),sample(i++,20,10));
            j=new Journal(dir,"leo");
            assert j.active().setup.meterStart==cycle[0] && j.active().first().remaining==10;
            j.finish(sample(i++,70,35),Journal.difference(cycle[0],cycle[1]));
            j=new Journal(dir,"leo");
            assert j.active()==null;
            Journal.Session s=j.history().get(0);
            assert s.meterEnd()==cycle[1] && s.batteryKwh()==25;
            assert Math.abs(s.lossPercent()-100*(s.meterKwh-25)/s.meterKwh)<1e-8;
            assert Double.compare(Journal.suggestion(j.history()),cycle[2])==0;
        }
        Journal j=new Journal(dir,"other");
        assert Double.isNaN(Journal.suggestion(j.history()));
        j.start(new Journal.Setup("AC",60,1,230,16,0),sample(i++,20,10));
        Journal.Session s=j.finish(sample(i++,70,NaN),NaN);
        assert s.batteryKwh()==27 && Double.isNaN(s.lossPercent());
        j.setMeter(s,30);
        assert new Journal(dir,"other").history().get(0).lossPercent()==10;
        try { Journal.difference(45,30); throw new AssertionError(); }catch(IllegalArgumentException expected){}
        System.out.println("PASS restart, meter habits, profile isolation, energy priority, fallback and late meter");
    }
}

package io.github.vantoplus.chargexplorer;
import java.io.File;
import java.nio.file.Files;
import static java.lang.Double.NaN;
class LossTest {
    static Journal.Sample point(int t,int soc,double count){
        return new Journal.Sample(t,soc,90,20,22,24,18,150,Journal.Source.VEHICLE,500,count,soc*.5,true);
    }
    public static void main(String[] args)throws Exception{
        File dir=Files.createTempDirectory("loss").toFile();
        Journal j=new Journal(dir,"demo");
        Journal.Setup setup=new Journal.Setup("AC",60,1,230,16);
        j.start(setup,point(1,20,0));
        j.finish(point(2,70,28),30);
        Journal.Session s=new Journal(dir,"demo").history().get(0);
        assert s.first().adbCounter && s.last().remaining==35;
        assert s.lossKwh()==5 && s.counterLoss()==2;
        j.start(setup,point(3,20,2));
        j.add(point(4,21,0));
        assert Double.isNaN(j.finish(point(5,70,28),30).counterLoss());
        j.start(setup,point(6,20,NaN));
        assert Double.isNaN(j.finish(point(7,70,28),30).counterLoss());
        j.start(setup,point(8,20,0));
        assert Double.isNaN(j.finish(point(9,70,31),30).counterLoss());
        Journal.Setup ac=new Journal.Setup("AC",72.9,1,226,23);
        j.start(ac,new Journal.Sample(10,17,98,NaN,NaN,NaN,NaN,NaN,Journal.Source.VEHICLE,NaN,NaN,11.50,false));
        Journal.Session pair=j.finish(new Journal.Sample(11,100,NaN,NaN,NaN,NaN,NaN,NaN,Journal.Source.VEHICLE,NaN,NaN,71.80,false),61.97);
        assert pair.health()==98 && Math.abs(pair.capacityKwh()-71.442)<1e-8;
        assert Math.abs(pair.readingsKwh()-60.30)<1e-8 && Math.abs(pair.socKwh()-59.29686)<1e-8;
        assert Math.round(pair.lossPercent(pair.readingsKwh())*100)==269;
        assert Math.round(pair.lossPercent(pair.socKwh())*100)==431;
        assert Double.isNaN(pair.lossKwh(62));
        j.start(ac,new Journal.Sample(12,17,97,NaN,NaN,NaN,NaN,NaN));
        Journal.Session soc=j.finish(new Journal.Sample(13,100,98,NaN,NaN,NaN,NaN,NaN),61.97);
        assert soc.health()==98 && Double.isNaN(soc.readingsKwh()) && soc.socKwh()==pair.socKwh();
        assert "20".equals(LocalAdb.decode("remaining","Parcel(00000000 41a00000)"));
        System.out.println("PASS loss comparison, reset, absent and inconsistent counters, ADB data round trip");
    }
}

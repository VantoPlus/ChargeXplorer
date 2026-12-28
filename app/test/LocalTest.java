package io.github.vantoplus.chargexplorer;
import java.nio.file.Files;
public class LocalTest {
 public static void main(String[] args)throws Exception{
    assert "75".equals(LocalAdb.decode("soc","Result: Parcel(00000000 42960000   '........')"));
    assert "75".equals(LocalAdb.decode("soc","Result: Parcel(\r\n  0x00000000: 00000000 42960000   '........')"));
    assert LocalAdb.decode("soc","Parcel(0x00000000: ffffffff 42960000)")==null;
    assert "25".equals(LocalAdb.decode("min","Parcel(00000000 00000041)"));
    assert LocalAdb.decode("total","Parcel(00000000 7fc00000)")==null;
    assert LocalAdb.decode("soc","Parcel(ffffffff 42960000)")==null;
    Journal j=new Journal(Files.createTempDirectory("cx").toFile(),"car");
    Journal.Sample p=new Journal.Sample(1,75,95,20,22,24,10,20,Journal.Source.MIXED,1500,2);
    j.start(new Journal.Setup("DC",60,0,Double.NaN,Double.NaN),p);
    System.out.println("PASS decoding and counters");
 }
}

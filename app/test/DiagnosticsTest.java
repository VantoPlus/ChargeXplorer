package io.github.vantoplus.chargexplorer;
import java.io.*;
import java.nio.file.Files;
import java.util.*;

public class DiagnosticsTest {
    public static void main(String[] args)throws Exception {
        Diagnostics d=new Diagnostics();
        d.plan="target=80";
        for(int i=0;i<31;i++) d.poll("5555",Collections.singletonMap("soc",""+i),"soc/1246777400=42960000");
        d.fail("GB 1039 Timeout");
        d.init("CNXN OK");
        Map<String,Object> prefs=new HashMap<>();
        prefs.put("privateKey","DO_NOT_INCLUDE");prefs.put("soc","DO_NOT_INCLUDE");
        String header=d.snapshot("Song Plus","timeout",prefs);
        assert !header.contains("DO_NOT_INCLUDE") && !header.contains("{soc=0}") && header.contains("{soc=30}");
        assert header.contains("[Plan]") && header.contains("target=80") && header.contains("GB 1039 Timeout");
        assert header.contains("CNXN OK");
        Journal j=new Journal(Files.createTempDirectory("cx36").toFile(),"song");
        j.start(new Journal.Setup("AC",60,1,230,16,0),SessionTest.sample(1,20,10));
        j.finish(SessionTest.sample(2,70,35),30);
        j.start(new Journal.Setup("DC",60,0,Double.NaN,Double.NaN),SessionTest.sample(3,30,15));
        StringWriter w=new StringWriter();
        Diagnostics.journal(w,j.history());
        String s=w.toString();
        assert s.contains("sessions=2") && s.contains("active=true") && s.contains("active=false");
        assert s.contains("AC completed=1 withLoss=1") && s.contains("DC completed=0");
        assert j.active()!=null && j.history().size()==2;
        System.out.println("PASS diagnostics: bounded samples, init failures, redaction, history, active session, analysis");
    }
}

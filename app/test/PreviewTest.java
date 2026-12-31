// Copyright (c) 2026 VantoPlus
// SPDX-License-Identifier: MIT
package io.github.vantoplus.chargexplorer;

import java.io.File;
import java.io.StringWriter;
import java.nio.file.Files;
import java.time.*;
import static java.lang.Double.NaN;

public class PreviewTest {
    static Journal.Sample point(long t, double soc) {
        return new Journal.Sample(t,soc,96,NaN,NaN,NaN,NaN,NaN);
    }
    interface Run { void run() throws Exception; }
    static void reject(Run action) throws Exception {
        try {action.run(); throw new AssertionError("Invalid entry accepted");}
        catch (DateTimeException | IllegalArgumentException expected) {}
    }
    public static void main(String[] args) throws Exception {
        assert Language.index(null,false)==0 && Language.index(null,true)==1 && Language.index("ja",true)==8;
        assert Language.currency("byn").equals("BYN") && Language.currency(Language.CURRENCIES[1]).length()==3;
        reject(()->Language.currency("12A"));
        reject(()->Language.currency("USDT"));
        String name=ReportName.PREFIX+"20261227-103001-abcdef01.txt";
        assert ReportName.valid(name) && !ReportName.valid("../"+name) && !ReportName.valid(name+".txt") && !ReportName.valid(null);
        ZoneId zone=ZoneId.of("Europe/Berlin");
        reject(()->RecordTime.parse("31.11.2026","01:23",zone));
        reject(()->RecordTime.parse("29.03.2026","02:15",zone));
        reject(()->RecordTime.parse("25.10.2026","02:15",zone));
        assert "08:05".equals(LocalTime.of(8,5,42).format(RecordTime.TIME));
        long start=RecordTime.parse("27.11.2026","22:30:00",zone);
        long end=RecordTime.parse("28.11.2026","07:45",zone);
        assert end-start==555*60000L;
        File folder=Files.createTempDirectory("cx08").toFile();
        Journal j=new Journal(folder,"car");
        Journal.Setup ac=new Journal.Setup("AC",60,1,230,16,1240.5);
        Tariff own=new Tariff(Tariff.Type.OWN,Planner.number("0,35"),NaN,false,"BYN");
        Tariff fast=new Tariff(Tariff.Type.FAST,0.75,NaN,false,"EUR");
        Tariff slow=new Tariff(Tariff.Type.SLOW,0.25,NaN,false,"USD");
        assert fast.cost(12)==9.0 && slow.cost(2.02)==0.51;
        assert Double.isNaN(new Tariff(Tariff.Type.OWN,0,2,false,"USD").inferredKwh());
        reject(()->new Tariff(Tariff.Type.OWN,-1,0,false,"USD"));
        j.start(ac,point(end+100000,38),fast);
        j.finish(point(end+200000,80),15,fast);
        j.start(ac,point(start-200000,38),own);
        j.finish(point(start-100000,70),9.25,own);
        assert Journal.suggestionBefore(j.history(),start)==1249.75;
        j.start(ac,point(start,38),own);
        assert new Journal(folder,"car").active().tariff.rate==0.35;
        reject(()->j.finish(point(start-1,50),1));
        reject(()->j.finish(point(end+150000,80),1));
        Tariff paid=new Tariff(Tariff.Type.OWN,0.35,11.90,false,"BYN");
        Journal.Session saved=j.finish(point(end,90),NaN,paid);
        assert saved.meterKwh==34 && saved.meterEnd()==1274.5 && saved.tariff.estimatedMeter;
        Journal other=new Journal(folder,"car");
        assert other.history().size()==3 && other.history().get(1).first().time==start;
        assert other.history().get(1).tariff.cost(34)==11.90 && other.history().get(1).tariff.currency.equals("BYN");
        assert Journal.suggestionBefore(other.history(),end+400000)==1274.5;
        StringWriter csv=new StringWriter();
        Journal.export(other.history().get(1),csv);
        assert csv.toString().contains(",OWN,0.35,11.9,11.9,true,BYN") && csv.toString().contains(Instant.ofEpochMilli(start).toString());
        reject(()->other.start(ac,point(start+100,38),own));
        Journal.Session corrected=other.setMeter(saved,33.8);
        assert !corrected.tariff.estimatedMeter && corrected.tariff.cost(33.8)==11.90;
        other.start(ac,point(end+300000,38),own);
        Journal.Session manual=other.finish(point(end+400000,65),23.25,paid);
        assert manual.meterKwh==23.25 && !manual.tariff.estimatedMeter;
        System.out.println("PASS backdated entries, DST, overlap, 38% SOC, rate/cost, meter, currency, CSV, report names");
    }
}

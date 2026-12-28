// Copyright (c) 2026 VantoPlus
// SPDX-License-Identifier: MIT
package io.github.vantoplus.chargexplorer;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.io.StringWriter;
import java.nio.file.Files;
import java.util.List;
import static java.lang.Double.NaN;

/** Synthetic observations only. Run with assertions enabled. */
public final class JournalTest {
    private static Journal.Sample point(long time, double soc) {
        return new Journal.Sample(time, soc, 90, 16, NaN, 23, -2, 1234.5);
    }

    private interface Action { void run() throws IOException; }

    private static void reject(Action action) throws IOException {
        try {
            action.run();
            throw new AssertionError("Invalid input accepted.");
        } catch (IllegalArgumentException expected) {
            // A rejected edit must not change the journal.
        }
    }

    public static void main(String[] args) throws IOException {
        File directory = Files.createTempDirectory("journal-test").toFile();
        try {
            exercise(directory);
        } finally {
            File[] files = directory.listFiles();
            if (files != null) for (File file : files) Files.delete(file.toPath());
            Files.delete(directory.toPath());
        }
        System.out.println("Journal tests passed.");
    }

    private static void exercise(File directory) throws IOException {
        reject(() -> new Journal(directory, "../unsafe"));
        reject(() -> new Journal.Setup("AC", 60, 2, 230, 16));
        reject(() -> point(1, NaN));
        reject(() -> new Journal.Sample(1, 1, 90, 15, 12, 20, NaN, 12));
        Journal log = new Journal(directory, "alpha");
        Journal.Setup ac = new Journal.Setup("AC", 60, 1, 230, 16);
        Journal.Session snapshot = log.start(ac, point(1000, 0));
        reject(() -> log.start(ac, point(1500, 5)));
        reject(() -> log.add(point(900, 5)));
        assert new Journal(directory, "beta").active() == null;
        Journal otherWindow = new Journal(directory, "alpha");
        otherWindow.add(point(2000, 20));
        assert snapshot.points.size() == 1 && log.active().points.size() == 2;
        File file = new File(directory, "sessions-alpha.cxj");
        try (FileOutputStream output = new FileOutputStream(file, true)) {
            output.write(new byte[] {0, 0, 0, 83, -1, -1, -1, -84, 1});
        }
        assert new Journal(directory, "alpha").active().points.size() == 2;
        log.add(point(3000, 50));
        reject(() -> log.finish(point(3000, 51), 30));
        Journal.Session done = log.finish(point(3000, 50), NaN);
        assert done.points.size() == 3 && done.complete();
        assert done.batteryKwh() == 27 && Double.isNaN(done.lossPercent());
        assert otherWindow.active() == null;
        reject(() -> log.setMeter(done, 0));
        assert Double.isNaN(log.setMeter(done, 25).lossKwh());
        Journal.Session updated = otherWindow.setMeter(done, 30);
        assert updated.lossKwh() == 3 && updated.lossPercent() == 10;
        reject(() -> new Journal(directory, "beta").setMeter(done, 32));
        StringWriter csv = new StringWriter();
        Journal.export(updated, csv);
        String[] lines = csv.toString().split("\n");
        assert lines.length == 4 && lines[1].contains("MANUAL,0.0,90.0,16.0,,23.0");
        for (String line : lines) assert line.split(",", -1).length == 32;
        assert lines[3].endsWith(",true,30.0,27.0,3.0,10.0,NONE,,,,false,");

        Journal.Setup dc = new Journal.Setup("DC", NaN, 0, NaN, NaN);
        log.start(dc, point(4000, 90));
        Journal.Session incomplete = log.finish(point(5000, 92), 2);
        assert Double.isNaN(incomplete.batteryKwh());
        List<Journal.Session> history = new Journal(directory, "alpha").history();
        assert history.size() == 2 && history.get(0).setup.mode.equals("DC");
        assert history.get(1).lossPercent() == 10 && history.get(1).first().odo == 1234.5;
        assert history.get(1).last().outside == -2 && history.get(1).first().odo == 1234.5;
        try (RandomAccessFile raw = new RandomAccessFile(file, "rw")) {
            raw.seek(raw.length() - 1);
            int last = raw.readUnsignedByte();
            raw.seek(raw.length() - 1);
            raw.writeByte(last ^ 1);
        }
        try {
            new Journal(directory, "alpha");
            throw new AssertionError("Checksum error ignored.");
        } catch (IOException expected) {
            assert expected.getMessage().contains("Damaged");
        }
    }
}

// Copyright (c) 2026 VantoPlus
// SPDX-License-Identifier: MIT
package io.github.vantoplus.chargexplorer;

public final class PlannerTest {
    private static Planner.Input example() {
        Planner.Input in = new Planner.Input();
        in.soc = 25;
        in.target = 75;
        in.nominalKwh = 50;
        in.soh = 80;
        in.lossPct = 20;
        in.volts = 250;
        in.hours = 11;
        in.ampSteps = "6 8 10 12 16 20";
        in.circuitAmps = 20;
        return in;
    }

    private static void close(double expected, double actual) {
        if (!(Math.abs(expected - actual) < 1e-8)) {
            throw new AssertionError("Expected " + expected + ", got " + actual);
        }
    }

    private static void reject(Runnable action) {
        try {
            action.run();
            throw new AssertionError("Invalid input accepted");
        } catch (IllegalArgumentException expected) {
            // Input validation must fail before a current can be recommended.
        }
    }

    private static void delayedStart() {
        Planner.Input p = new Planner.Input();
        p.soc = 0;
        p.soh = 100;
        p.nominalKwh = 11.04;
        p.circuitAmps = 20;
        p.ampSteps = "8 10 12 16";
        p.delaySteps = "1 2 3 4";
        p.hours = 10;
        p.fastest = true;
        Planner.Result r = Planner.calculate(p);
        close(8, r.amps);
        close(4, r.delayHours);
        close(6, r.durationHours);
        long now = 22 * 3600000L;
        close(26 * 3600000L, r.startMillis(now));
        close(32 * 3600000L, r.finishMillis(now));
        p.hours = 9;
        close(10, Planner.calculate(p).amps);
        Planner.Result lower = Planner.calculate(p, -1);
        close(8, lower.amps);
        close(3, lower.delayHours);
        Planner.Result higher = Planner.calculate(p, 1);
        close(12, higher.amps);
        close(4, higher.delayHours);
        close(4, higher.durationHours);
        p.hours = 7.5;
        close(16, Planner.calculate(p).amps);
        for (double h : new double[]{7, Math.nextDown(7.0), Math.nextUp(7.0), 6.99, 3.5, 3, 2.999}) {
            p.hours = h;
            r = Planner.calculate(p);
            close(16, r.amps);
            close(h > 6.99 ? 4 : h == 6.99 ? 3 : 0, r.delayHours);
            if (r.possible != (h >= 3)) throw new AssertionError(h);
        }
        p.hours = 3.3;
        lower = Planner.calculate(p, -1);
        if (lower.possible) throw new AssertionError();
        close(0, lower.delayHours);
        close(82.5, Planner.forecast(p, lower.delayHours, lower.amps));
        p.fastest = false;
        p.hours = 9;
        close(8, Planner.calculate(p).amps);
        close(0, Planner.calculate(p).delayHours);
        p.fastest = true;
        p.delaySteps = "0.01";
        p.nominalKwh = 1.84 * 1.01;
        r = Planner.calculate(p);
        now = 24 * 3600000L - 40000;
        close(1, r.delayMinutes());
        close(61, r.durationMinutes());
        close(24 * 3600000L + 20000, r.startMillis(now));
        close(now + 62 * 60000L, r.finishMillis(now));
    }

    public static void main(String[] args) {
        delayedStart();
        Planner.Input forecast = new Planner.Input();
        forecast.nominalKwh = 50; forecast.soh = 100; forecast.volts = 250;
        forecast.soc = 50; forecast.phases = 1; forecast.pf = 1; forecast.lossPct = 0; forecast.hours = 2;
        assert Planner.forecast(forecast, 1, 20) == 60;
        assert Planner.forecast(forecast, 2, 20) == 50;
        assert Planner.forecast(forecast, 0, 120) == 100;
        String entries = "  6,16  16.5 18 16  20";
        java.util.List<String> marked = new java.util.ArrayList<>();
        for (double limit : new double[]{16, 20, Double.NaN}) {
            marked.clear();
            Planner.markInvalidCurrents(entries, limit, (a, b) -> marked.add(entries.substring(a, b)));
            if (limit == 16 ? !marked.equals(java.util.Arrays.asList("16.5", "18", "20"))
                    : !marked.isEmpty()) throw new AssertionError(marked);
        }
        Planner.Input in = example();
        Planner.Result result = Planner.calculate(in);
        close(40, result.usableKwh);
        close(20, result.batteryKwh);
        close(25, result.gridKwh);
        close(10, result.amps);
        close(10, result.durationHours);
        close(0, result.delayHours);
        if (!result.possible || result.done) throw new AssertionError();
        in.phases = 3;
        in.pf = 0.8;
        close(6, Planner.calculate(in).amps);
        in.ampSteps = "16 8 6";
        in.delaySteps = "9 1 4 8";
        close(0, Planner.calculate(in).delayHours);
        in.fastest = true;
        result = Planner.calculate(in);
        close(16, result.amps);
        close(8, result.delayHours);
        in.delaySteps = "9";
        if (!Planner.calculate(in).possible) throw new AssertionError();
        close(0, Planner.calculate(in).delayHours);
        in.delaySteps = "";
        close(6, Planner.calculate(in).amps);
        in.ampSteps = "6, 20.00001";
        close(6, Planner.calculate(in).amps);
        in.ampSteps = "20.00001";
        reject(() -> Planner.calculate(in));
        close(3, Planner.steps("1,2 3", true).length);
        in.ampSteps = "";
        reject(() -> Planner.calculate(in));
        in.ampSteps = "12.5";
        close(12.5, Planner.calculate(in).amps);

        Planner.Input guard = example();
        guard.circuitAmps = 0;
        reject(() -> Planner.calculate(guard));
        guard.circuitAmps = -1;
        reject(() -> Planner.calculate(guard));
        guard.circuitAmps = Double.POSITIVE_INFINITY;
        reject(() -> Planner.calculate(guard));
        guard.target = guard.soc;
        result = Planner.calculate(guard);
        if (!result.done || !result.possible) throw new AssertionError();
        close(0, result.amps);
        guard.target = 75;
        guard.circuitAmps = 9.999;
        guard.ampSteps = "9.999";
        close(9.999, Planner.calculate(guard).amps);
        guard.circuitAmps = Double.NaN;
        reject(() -> Planner.calculate(guard));
        guard.circuitAmps = 10;
        guard.lossPct = 100;
        reject(() -> Planner.calculate(guard));
        close(0.92, Planner.number(" 0,92 "));
        for (String malformed : new String[]{"", "0x12", "1.2.3", "NaN", "2e5", "1,"}) {
            reject(() -> Planner.number(malformed));
        }
        System.out.println("Planner tests passed");
    }
}

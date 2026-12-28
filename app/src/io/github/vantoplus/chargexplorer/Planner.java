// Copyright (c) 2026 VantoPlus
// SPDX-License-Identifier: MIT
package io.github.vantoplus.chargexplorer;

import java.util.Arrays;
import java.util.regex.Pattern;

/**
 * Constant-power AC estimate. All current values are per phase. This class has
 * no device access and can neither inspect a circuit nor control an EVSE.
 */
public final class Planner {
    private Planner() {}

    public static final class Input {
        public double soc = Double.NaN;
        public double target = 100;
        public double nominalKwh;
        public double soh;
        /** Percentage of the energy drawn from the grid that is lost. */
        public double lossPct;
        public double pf = 1;
        /** Line-to-neutral RMS voltage, also for a three-phase supply. */
        public double volts = 230;
        public int phases = 1;
        public double hours;
        public double circuitAmps;
        public boolean fastest;
        /** Blank delay steps disable the timer. */
        public String ampSteps = "";
        public String delaySteps = "";
    }

    public static final class Result {
        long delayMinutes() { return Math.round(delayHours * 60); }
        long durationMinutes() { return Math.round(durationHours * 60); }
        long startMillis(long now) { return now + delayMinutes() * 60000L; }
        long finishMillis(long now) { return startMillis(now) + durationMinutes() * 60000L; }

        public final double usableKwh, batteryKwh, gridKwh;
        public final double limitAmps, amps, durationHours, delayHours;
        public final boolean possible, done;

        private Result(double usable, double battery, double grid, double limit,
                       double current, double duration, double delay, boolean fits) {
            usableKwh = usable;
            batteryKwh = battery;
            gridKwh = grid;
            limitAmps = limit;
            amps = current;
            durationHours = duration;
            delayHours = delay;
            possible = fits;
            done = battery == 0;
        }
    }

    private static final Pattern DECIMAL = Pattern.compile(
            "[+-]?(?:[0-9]+(?:[.,][0-9]+)?|[.,][0-9]+)");

    /** Accept decimal commas and points. Grouping separators are unsupported. */
    public static double number(String text) {
        String value = text == null ? "" : text.trim();
        if (!DECIMAL.matcher(value).matches()) {
            throw new IllegalArgumentException("Enter a decimal number.");
        }
        double n = Double.parseDouble(value.replace(',', '.'));
        if (!Double.isFinite(n)) throw new IllegalArgumentException("Number out of range.");
        return n;
    }

    private static void check(boolean valid, String message) {
        if (!valid) throw new IllegalArgumentException(message);
    }

    static double[] steps(String text, boolean delay) {
        if (text == null || text.trim().isEmpty()) return new double[0];
        String[] items = text.trim().split("[,\\s]+");
        double[] parsed = new double[items.length];
        for (int i = 0; i < items.length; i++) {
            parsed[i] = number(items[i]);
            check(delay ? parsed[i] >= 0 : parsed[i] > 0, delay
                    ? "Delays cannot be negative." : "Current steps must be positive.");
        }
        Arrays.sort(parsed);
        return parsed;
    }

    private static final Pattern TOKEN = Pattern.compile("[^,\\s]+");

    static void markInvalidCurrents(CharSequence text, double limit,
                                    java.util.function.BiConsumer<Integer, Integer> mark) {
        java.util.regex.Matcher item = TOKEN.matcher(text);
        while (item.find()) {
            try {
                double value = number(item.group());
                if (value > 0 && (Double.isNaN(limit) || value <= limit)) continue; // NaN means no line limit yet.
            } catch (IllegalArgumentException ignored) {
                // Mark incomplete entries without skipping the rest of the list.
            }
            mark.accept(item.start(), item.end());
        }
    }

    static double[] currents(String text, double limit) {
        double[] values = steps(text, false);
        check(values.length > 0, "Enter the supported charging currents.");
        int count = values.length;
        while (count > 0 && values[count - 1] > limit) count--;
        check(count > 0, "All currents exceed the line limit.");
        return Arrays.copyOf(values, count);
    }

    // Allow floating-point noise in time comparisons, never in current limits.
    private static boolean fits(double duration, double hours) {
        return hours > 0 && duration <= hours + 4 * Math.ulp(hours);
    }

    private static double lowestCurrent(double[] choices, double limit,
                                        double ampHours, double hours) {
        if (!fits(ampHours / limit, hours)) return limit;
        for (double step : choices) {
            if (step > limit) break;
            if (fits(ampHours / step, hours)) return step;
        }
        return limit;
    }

    /**
     * Estimate SOC at departure using the unrounded delay and selected current.
     */
    static double forecast(Input p,double delay,double amps){
        double kwh=Math.max(0,p.hours-delay)*amps*p.volts*p.phases*p.pf*(1-p.lossPct/100)/1000;
        return Math.min(100,p.soc+100*kwh/(p.nominalKwh*p.soh/100));
    }
    public static Result calculate(Input in) {
        return calculate(in, 0);
    }

    // Return null when there is no distinct step on the requested side.
    static Result calculate(Input in, int direction) {
        check(in.soc >= 0 && in.soc <= 100 && in.target >= 0 && in.target <= 100,
                "SOC and target must be between 0 and 100%.");
        check(in.nominalKwh > 0 && Double.isFinite(in.nominalKwh),
                "Enter the nominal battery capacity.");
        check(in.soh > 0 && in.soh <= 100, "SOH must be above 0 and at most 100%.");
        double usable = in.nominalKwh * (in.soh / 100);
        if (in.soc >= in.target) return new Result(usable, 0, 0, 0, 0, 0, 0, true);

        check(in.lossPct >= 0 && in.lossPct < 100, "Loss must be from 0 to below 100%.");
        check(in.phases == 1 || in.phases == 3, "Choose one or three phases.");
        check(in.volts > 0 && Double.isFinite(in.volts), "Enter the voltage per phase.");
        check(in.pf > 0 && in.pf <= 1, "Power factor must be above 0 and at most 1.");
        check(in.hours > 0 && Double.isFinite(in.hours), "Enter the time until departure.");
        check(in.circuitAmps > 0 && Double.isFinite(in.circuitAmps),
                "Enter the continuous current limit per phase in Grid.");

        double[] currents = currents(in.ampSteps, in.circuitAmps);
        double limit = currents[currents.length - 1];
        double[] delays = steps(in.delaySteps, true);
        boolean timed = delays.length > 0 && in.fastest;
        double budget = in.hours;
        double battery = usable * ((in.target - in.soc) / 100);
        double grid = battery / (1 - in.lossPct / 100);
        double ampHours = grid * 1000 / (in.phases * in.volts * in.pf);
        check(ampHours > 0 && Double.isFinite(ampHours), "Energy or power is out of range.");

        double maxDelay = timed ? delays[delays.length - 1] : 0;
        double earliestFinish = maxDelay + ampHours / limit;
        double current = timed && earliestFinish >= budget - 4 * Math.ulp(budget)
                ? limit : lowestCurrent(currents, limit, ampHours, budget - maxDelay);
        if (direction != 0) {
            int index = Arrays.binarySearch(currents, current);
            do {
                index += direction;
                if (index < 0 || index >= currents.length) return null;
            } while (currents[index] == current);
            current = currents[index];
        }
        double duration = ampHours / current;
        check(duration > 0 && Double.isFinite(duration), "Duration is out of range.");
        boolean possible = fits(duration, budget);
        double delay = 0;
        if (possible && timed) {
            for (double option : delays) {
                if (option >= budget || !fits(option + duration, budget)) break;
                delay = option;
            }
        }
        return new Result(usable, battery, grid, limit, current, duration, delay, possible);
    }
}

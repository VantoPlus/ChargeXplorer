// Copyright (c) 2026 VantoPlus
// SPDX-License-Identifier: MIT
package io.github.vantoplus.chargexplorer;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Views for a single session and for comparisons within one vehicle's journal. */
final class Charts {
    private Charts() {}

    private static final int LIME = 0xffe2ff50;
    private static final int TEXT = 0xfff7f9ff;
    private static final int MUTED = 0xffbec9e8;
    private static final int[] SERIES = {R.string.s_soc, R.string.s_min_alt, R.string.s_mean, R.string.s_max};
    private static final int[] COLORS = {0xff99a6ff, LIME, 0xff60d8ff, 0xffffce70, 0xffff899e};
    private static final long BREAK_MS = 15 * 60_000L;

    private static int dp(Context c, int value) {
        return Math.round(value * c.getResources().getDisplayMetrics().density);
    }

    private static LinearLayout panel(Context c) {
        LinearLayout layout = new LinearLayout(c);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setBackgroundColor(0xff171f38);
        int inset = dp(c, 12);
        layout.setPadding(inset, inset, inset, inset);
        return layout;
    }

    private static TextView note(LinearLayout parent, String text) {
        TextView label = new TextView(parent.getContext());
        label.setText(text);
        label.setTextColor(MUTED);
        label.setTextSize(14);
        parent.addView(label);
        return label;
    }

    static View session(Context c, Journal.Session session) {
        LinearLayout root = panel(c);
        if (session.points.isEmpty()) {
            note(root, (c.getString(R.string.s_no_samples_yet)));
            return root;
        }
        SharedPreferences prefs = c.getSharedPreferences("chart-options", Context.MODE_PRIVATE);
        String key = "session." + session.first().time;
        CheckBox bySoc = new CheckBox(c);
        bySoc.setText((c.getString(R.string.s_plot_against_soc_instead_of_time)));
        bySoc.setTextColor(TEXT);
        bySoc.setChecked(prefs.getBoolean(key, false));
        root.addView(bySoc);

        HorizontalScrollView scroll = new HorizontalScrollView(c);
        LinearLayout switches = new LinearLayout(c);
        scroll.addView(switches);
        root.addView(scroll);
        CheckBox[] enabled = new CheckBox[SERIES.length];
        LinearLayout plots = new LinearLayout(c);
        plots.setOrientation(LinearLayout.VERTICAL);
        root.addView(plots);
        note(root, (c.getString(R.string.s_points_follow_recording_order_missing_readings)));

        Runnable redraw = () -> {
            plots.removeAllViews();
            boolean soc = bySoc.isChecked();
            int size = session.points.size();
            double[] x = new double[size];
            long[] time = new long[size];
            double[][] y = new double[SERIES.length][size];
            for (int i = 0; i < size; i++) {
                Journal.Sample sample = session.points.get(i);
                time[i] = sample.time;
                x[i] = soc ? sample.soc : (time[i] - time[0]) / 60_000.0;
                y[0][i] = sample.soc;
                y[1][i] = sample.min;
                y[2][i] = sample.mean;
                y[3][i] = sample.max;
            }
            String axis = soc ? "SOC (%)" : (c.getString(R.string.s_elapsed_minutes));
            String[] titles = {"SOC (%)", (c.getString(R.string.s_battery_temperature_c))};
            int[][] groups = {{0}, {1, 2, 3}};
            int mask = 0;
            for (int i = 0; i < enabled.length; i++) {
                if (enabled[i].isChecked()) mask |= 1 << (i + 1);
            }
            prefs.edit().putBoolean(key, soc).putInt(key + "." + soc, mask).apply();
            for (int g = 0; g < groups.length; g++) {
                Plot plot = new Plot(c, x, time, axis);
                for (int i : groups[g]) {
                    if (enabled[i].isChecked()) plot.add(y[i], COLORS[i + 1]);
                }
                if (plot.lines.isEmpty()) continue;
                note(plots, titles[g]).setTextColor(TEXT);
                if (plot.vertical.empty()) note(plots, (c.getString(R.string.s_no_readings_for_the_selected_curves)));
                else plots.addView(plot, -1, dp(c, 154));
            }
            if (mask == 0) note(plots, (c.getString(R.string.s_select_a_curve_to_display)));
        };
        for (int i = 0; i < enabled.length; i++) {
            CheckBox box = new CheckBox(c);
            box.setText(SERIES[i]);
            box.setTextColor(COLORS[i + 1]);
            box.setOnClickListener(v -> redraw.run());
            switches.addView(box);
            enabled[i] = box;
        }
        Runnable restore = () -> {
            int mask = prefs.getInt(key + "." + bySoc.isChecked(), 31);
            for (int i = 0; i < enabled.length; i++) enabled[i].setChecked((mask & (1 << (i + 1))) != 0);
            redraw.run();
        };
        bySoc.setOnClickListener(v -> restore.run());
        restore.run();
        return root;
    }

    private enum Factor {
        START(R.string.s_starting_soc), END(R.string.s_final_soc_alt), GAIN(R.string.s_soc_gain_percentage_points),
        HEALTH(R.string.s_starting_soh), COLD(R.string.s_minimum_battery_temperature_at_start_c),
        TEMP(R.string.s_mean_battery_temperature_at_start_c), HOT(R.string.s_maximum_battery_temperature_at_start_c),
        RISE(R.string.s_mean_battery_temperature_change_c), AIR(R.string.s_outside_temperature_at_start_c),
        DISTANCE(R.string.s_starting_odometer_km),
        LENGTH(R.string.s_duration_minutes), ENERGY(R.string.s_meter_energy_kwh),
        AMPS(R.string.s_configured_ac_current_per_phase_a), POWER(R.string.s_configured_apparent_power_kva);

        final int title;
        Factor(int title) { this.title = title; }

        double value(Journal.Session session) {
            Journal.Sample start = session.first();
            Journal.Sample end = session.last();
            switch (this) {
                case START: return start.soc;
                case END: return end.soc;
                case GAIN: return end.soc - start.soc;
                case HEALTH: return start.soh;
                case COLD: return start.min;
                case TEMP: return start.mean;
                case HOT: return start.max;
                case RISE: return end.mean - start.mean;
                case AIR: return start.outside;
                case DISTANCE: return start.odo;
                case LENGTH: return (end.time - start.time) / 60_000.0;
                case ENERGY: return session.meterKwh;
                case AMPS: return session.setup.amps;
                case POWER: return session.setup.amps * session.setup.volts * session.setup.phases / 1000;
                default: throw new AssertionError(this);
            }
        }
    }

    static View insights(Dashboard c, List<Journal.Session> sessions) {
        LinearLayout root = panel(c);
        note(root, c.getString(R.string.s_estimated_losses_by_session_ac_and));
        Button choose = c.button(root, "", () -> {});
        LinearLayout results = new LinearLayout(c);
        results.setOrientation(LinearLayout.VERTICAL);
        root.addView(results);
        Factor[] factors = Factor.values();
        String[] titles = new String[factors.length];
        for (int i = 0; i < titles.length; i++) titles[i] = c.getString(factors[i].title);
        int[] selected = {0};
        Runnable redraw = () -> {
            results.removeAllViews();
            Factor factor = factors[selected[0]];
            choose.setText((c.getString(R.string.s_compare_by)) + titles[selected[0]]);
            for (int stage=0;stage<2;stage++) for (String mode : new String[]{"AC", "DC"}) {
                if ("DC".equals(mode) && (factor == Factor.AMPS || factor == Factor.POWER)) continue;
                int total = 0, count = 0;
                double sum = 0, input = 0;
                double[] xs = new double[sessions.size()];
                double[] ys = new double[sessions.size()];
                for (Journal.Session s : sessions) {
                    if (!mode.equals(s.setup.mode)) continue;
                    total++;
                    if (!s.complete()) continue;
                    double loss = s.pct(stage,false);
                    double value = factor.value(s);
                    if (!Double.isFinite(loss) || loss < 0 || loss > 100 || !Double.isFinite(value)) continue;
                    xs[count] = value;
                    ys[count] = loss;
                    sum += s.loss(stage,false);input += s.input(stage);
                    count++;
                }
                if(count==0)continue;
                note(results, c.getString(stage==0?R.string.cx_grid:R.string.cx_from)+" · "+c.getString(R.string.cx_car)+" · "+ mode + "  ·  " + count + (c.getString(R.string.s_of)) + total + (c.getString(R.string.s_sessions)) +
                        (count > 0 ? (c.getString(R.string.s_mean_loss)) + format(100*sum / input) + "%" : "")).setTextColor(TEXT);
                if (count == 0) continue;
                Plot scatter = new Plot(c, java.util.Arrays.copyOf(xs, count), null, (c.getString(R.string.s_factor_value)));
                scatter.add(java.util.Arrays.copyOf(ys, count), "AC".equals(mode) ? LIME : COLORS[0]);
                results.addView(scatter, -1, dp(c, 190));
                if (count < 5 || scatter.horizontal.low == scatter.horizontal.high) {
                    note(results, (c.getString(R.string.s_too_few_observations_or_too_little)));
                }
            }
            note(results, (c.getString(R.string.s_excludes_unfinished_sessions_missing_values_and)));
        };
        choose.setOnClickListener(v -> new AlertDialog.Builder(c).setTitle((c.getString(R.string.s_comparison_factor)))
                .setItems(titles, (dialog, position) -> {
                    selected[0] = position;
                    redraw.run();
                }).show());
        redraw.run();
        return root;
    }

    private static String format(double value) {
        return String.format(Locale.ENGLISH, "%.2f", value);
    }

    private static final class Range {
        double low = Double.POSITIVE_INFINITY;
        double high = Double.NEGATIVE_INFINITY;
        void include(double value) {
            if (Double.isFinite(value)) {
                low = Math.min(low, value);
                high = Math.max(high, value);
            }
        }
        boolean empty() { return high < low; }
        float fraction(double value) { return high == low ? 0.5f : (float) ((value - low) / (high - low)); }
    }

    /** A non-null time array identifies ordered measurements that can be joined. */
    private static final class Plot extends View {
        final double[] x;
        final long[] time;
        final String axis;
        final Range horizontal = new Range();
        final Range vertical = new Range();
        final List<double[]> lines = new ArrayList<>();
        final List<Integer> colors = new ArrayList<>();
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Plot(Context c, double[] x, long[] time, String axis) {
            super(c);
            this.x = x;
            this.time = time;
            this.axis = axis;
            for (double value : x) horizontal.include(value);
            paint.setTextSize(dp(c, 12));
        }

        void add(double[] y, int color) {
            lines.add(y);
            colors.add(color);
            for (double value : y) vertical.include(value);
            setContentDescription(axis + ", " + x.length + " points");
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (horizontal.empty() || vertical.empty()) return;
            float unit = getResources().getDisplayMetrics().density;
            String min = format(vertical.low);
            String max = format(vertical.high);
            float left = Math.max(paint.measureText(min), paint.measureText(max)) + 9 * unit;
            float right = getWidth() - 6 * unit;
            float top = 12 * unit;
            float bottom = getHeight() - 32 * unit;
            if (right <= left || bottom <= top) return;
            paint.setStrokeWidth(unit);
            paint.setColor(0xff465577);
            canvas.drawLine(left, top, left, bottom, paint);
            canvas.drawLine(left, bottom, right, bottom, paint);
            paint.setColor(MUTED);
            if (vertical.low == vertical.high) canvas.drawText(min, 0, (top + bottom) / 2, paint);
            else {
                canvas.drawText(max, 0, top, paint);
                canvas.drawText(min, 0, bottom, paint);
            }
            String first = format(horizontal.low);
            String last = format(horizontal.high);
            float base = bottom + 21 * unit;
            float labelX = (left + right - paint.measureText(axis)) / 2;
            if (horizontal.low == horizontal.high) {
                String only = axis + " " + first;
                canvas.drawText(only, (left + right - paint.measureText(only)) / 2, base, paint);
            } else {
                canvas.drawText(first, left, base, paint);
                canvas.drawText(last, right - paint.measureText(last), base, paint);
                if (labelX > left + Math.max(paint.measureText(first), paint.measureText(last)) + 4 * unit)
                    canvas.drawText(axis, labelX, base, paint);
            }
            paint.setStrokeWidth(2 * unit);
            for (int n = 0; n < lines.size(); n++) {
                paint.setColor(colors.get(n));
                double[] y = lines.get(n);
                float previousX = 0, previousY = 0;
                boolean connect = false;
                for (int i = 0; i < x.length; i++) {
                    if (!Double.isFinite(x[i]) || !Double.isFinite(y[i])) {
                        connect = false;
                        continue;
                    }
                    float a = left + horizontal.fraction(x[i]) * (right - left);
                    float b = bottom - vertical.fraction(y[i]) * (bottom - top);
                    if (connect && time != null && time[i] - time[i - 1] <= BREAK_MS)
                        canvas.drawLine(previousX, previousY, a, b, paint);
                    canvas.drawCircle(a, b, (time == null ? 4 : 2.5f) * unit, paint);
                    previousX = a;
                    previousY = b;
                    connect = true;
                }
            }
        }
    }
}

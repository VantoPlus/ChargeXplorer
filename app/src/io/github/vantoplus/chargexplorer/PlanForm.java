// Copyright (c) 2026 VantoPlus
// SPDX-License-Identifier: MIT
package io.github.vantoplus.chargexplorer;

import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.SharedPreferences;
import android.view.View;
import android.text.Editable;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.widget.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

import static io.github.vantoplus.chargexplorer.Dashboard.*;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import java.time.format.DateTimeFormatter;
import static android.view.ViewGroup.LayoutParams.*;

final class PlanForm {
    private final Dashboard ui;
    private final SharedPreferences prefs;
    final Map<String,EditText> inputs = new LinkedHashMap<>();
    private final TextView capacity, needed, status;
    private final TextView[] amps, pause, start, duration, end, forecast, grid, battery;
    private final Button date, time;
    private boolean updatingHours;
    private LocalTime departureTime;
    private final DateTimeFormatter dayFormat;
    private final CheckBox maximum;
    private boolean invalid;
    private final Runnable tick = new Runnable() {
        public void run() {
            if (!status.isAttachedToWindow()) return;
            update();
            status.postDelayed(this, 15000);
        }
    };

    PlanForm(Dashboard ui, LinearLayout page, LinearLayout output) {
        this.ui = ui;
        dayFormat = DateTimeFormatter.ofPattern("EEE, dd.MM", ui.getResources().getConfiguration().getLocales().get(0));
        prefs = ui.draft;
        LinearLayout supply = page;
        if (ui.dualInputs()) {
            LinearLayout columns = ui.row(page);
            columns.setBaselineAligned(false);
            page = ui.column();
            supply = ui.column();
            columns.addView(page, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
            LinearLayout.LayoutParams right = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1);
            right.leftMargin = ui.dp(8);
            columns.addView(supply, right);
        }
        LinearLayout t = ui.card(page, ui.getString(R.string.s_charging_time));
        input(t, "hours", ui.getString(R.string.s_hours_until_departure), "", ui.getString(R.string.s_h).trim(), R.string.s_hh_hh_or_hh_mm);
        LinearLayout departure = ui.row(t);
        departure.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        TextView departureLabel = ui.text(departure, ui.getString(R.string.s_departure), MUTED, 14);
        departureLabel.setLayoutParams(new LinearLayout.LayoutParams(0, fieldHeight(), 1f));
        departureLabel.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        departureLabel.setPadding(0, 0, ui.dp(6), 0);
        date = new Button(ui);
        time = new Button(ui);
        for (Button button : new Button[]{date, time}) {
            button.setAllCaps(false);
            button.setTextColor(BLUE);
            button.setTextSize(15);
            button.setBackground(ui.round(FIELD, 7));
            button.setPadding(0, 0, 0, 0);
            button.setMinHeight(0);
        }
        int panel = panelWidth();
        departure.addView(date, Math.max(ui.dp(96), Math.round(panel * .30f)), fieldHeight());
        LinearLayout.LayoutParams clockParams = new LinearLayout.LayoutParams(numberWidth(), fieldHeight());
        clockParams.leftMargin = ui.dp(6);
        departure.addView(time, clockParams);
        addUnit(departure, "");
        time.setOnClickListener(v -> pickTime());
        date.setOnClickListener(v -> pickDate());
        maximum = new CheckBox(ui);
        maximum.setContentDescription(ui.getString(R.string.s_maximum_current_with_late_start));
        maximum.setOnClickListener(v -> {
            prefs.edit().putBoolean("fastest", maximum.isChecked()).apply();
            update();
        });
        pair(t, ui.getString(R.string.s_maximum_current_with_late_start), maximum, "", R.string.s_use_maximum_current_with_the_latest);

        LinearLayout b = ui.card(page, ui.getString(R.string.s_battery_alt));
        input(b, "soc", ui.getString(R.string.s_current_soc), "", "%", 0);
        input(b, "target", ui.getString(R.string.s_target_soc), "100", "%", 0);
        input(b, "loss", ui.getString(R.string.s_average_losses), "17", "%", R.string.s_average_slow_ac_charging_losses);
        input(b, "nominal", ui.getString(R.string.s_plan_nominal), "", ui.getString(R.string.s_kwh).trim(), 0);
        input(b, "soh", ui.getString(R.string.s_state_of_health), "", "%", 0);
        capacity = value(b, ui.getString(R.string.s_current_capacity));
        needed = value(b, ui.getString(R.string.s_charge_needed_estimate));

        LinearLayout g = ui.card(supply, ui.getString(R.string.s_grid));
        input(g, "volts", ui.getString(R.string.s_voltage_during_charging_v), "230", ui.getString(R.string.s_v).trim(), 0);
        input(g, "phases", ui.getString(R.string.cx_phases), "1", "", 0);
        input(g, "pf", ui.getString(R.string.s_power_factor_pf), "1", "", 0);
        input(g, "limit", ui.getString(R.string.s_continuous_line_limit_a_per_phase), "16", ui.getString(R.string.s_a).trim(), R.string.s_check_continuous_wiring_and_outlet_ratings);

        LinearLayout c = ui.card(supply, ui.getString(R.string.s_charger));
        input(c, "ampSteps", ui.getString(R.string.s_charger_currents_for_this_line_a),
                "6,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,31,32", "", R.string.s_separate_supported_currents_with_spaces_respect);
        input(c, "delaySteps", ui.getString(R.string.s_delay_options_h), "1,2,3,4,5,6,7,8,9,10,11,12", "", R.string.s_enter_the_charging_start_delays_supported);

        LinearLayout r = ui.card(output, ui.getString(R.string.s_calculated_values));
        TextView[] header = comparison(r, ui.getString(R.string.s_parameter));
        header[0].setText(ui.getString(R.string.s_lower));
        header[1].setText(ui.getString(R.string.s_suggested));
        header[2].setText(ui.getString(R.string.s_higher));
        for (TextView cell : header) cell.setTextSize(12);
        amps = comparison(r, ui.getString(R.string.s_current));
        amps[1].setTextSize(28);
        amps[1].getLayoutParams().height = WRAP_CONTENT;
        status = ui.text(r, "", ALERT, 15);
        divider(r);
        LinearLayout delaySection = new LinearLayout(ui);
        delaySection.setOrientation(LinearLayout.VERTICAL);
        r.addView(delaySection, MATCH_PARENT, WRAP_CONTENT);
        pause = comparison(delaySection, ui.getString(R.string.s_start_delay));
        start = comparison(r, ui.getString(R.string.s_start_alt));
        duration = comparison(r, ui.getString(R.string.s_duration));
        forecast = comparison(r, ui.getString(R.string.s_soc_at_departure_without_cutoff));
        end = comparison(r, ui.getString(R.string.s_finish_alt));
        divider(r);
        grid = comparison(r, ui.getString(R.string.s_grid_energy_estimate));
        battery = comparison(r, ui.getString(R.string.s_battery_energy_estimate));
        inputs.forEach((key, edit) -> Dashboard.onText(edit, () -> {
            if (updatingHours) return;
            if (!ui.autoInput(key)) {
                SharedPreferences.Editor change = prefs.edit().putString(key, raw(key));
                if (key.equals("hours")) change.remove("depart");
                change.apply();
            }
            update();
        }));
        status.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            public void onViewAttachedToWindow(View v) { status.post(tick); }
            public void onViewDetachedFromWindow(View v) { status.removeCallbacks(tick); }
        });
        update();
        if (status.isAttachedToWindow()) status.postDelayed(tick, 15000);
    }

    private void divider(LinearLayout parent) {
        View line = new View(ui);
        line.setBackgroundColor(FIELD);
        parent.addView(line, MATCH_PARENT, ui.dp(1));
    }

    private int fieldHeight() {
        return ui.dp(Math.round(38 * Math.max(1f, ui.getResources().getConfiguration().fontScale)));
    }

    private void help(TextView label, int message) {
        if (message == 0) return;
        String title = label.getText().toString();
        android.text.SpannableString mark = new android.text.SpannableString("  ⓘ");
        mark.setSpan(new ForegroundColorSpan(BLUE), 2, 3, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        label.append(mark);
        label.setMinHeight(fieldHeight());
        label.setOnClickListener(v -> new AlertDialog.Builder(ui).setTitle(title).setMessage(message)
                .setPositiveButton(android.R.string.ok, null).show());
    }

    private int panelWidth() {
        int width = ui.getResources().getConfiguration().screenWidthDp;
        return ui.dp((int)(width * (ui.dualInputs() ? .325f : ui.wide() ? .56f : 1f)) - 38);
    }

    private int numberWidth() {
        float scale = ui.getResources().getConfiguration().fontScale;
        return Math.max(Math.round(panelWidth() * .15f), ui.dp(Math.round(56 * scale)));
    }

    private void pair(LinearLayout parent, String title, TextView field, String unit, int hint) {
        LinearLayout row = ui.row(parent);
        row.setBaselineAligned(false);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, ui.dp(1), 0, ui.dp(1));
        TextView label = ui.text(row, title, MUTED, 14);
        label.setPadding(0, ui.dp(2), 0, ui.dp(2));
        label.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        boolean compact = unit != null;
        if (!compact) label.setSingleLine(false);
        label.setLayoutParams(new LinearLayout.LayoutParams(0, WRAP_CONTENT, compact ? 77 : 14));
        field.setId(View.generateViewId());
        field.setSaveEnabled(false);
        label.setLabelFor(field.getId());
        help(label, hint);
        field.setGravity((compact ? Gravity.CENTER_HORIZONTAL : Gravity.START) | Gravity.CENTER_VERTICAL);
        int number = numberWidth();
        LinearLayout.LayoutParams params = compact
                ? new LinearLayout.LayoutParams(number, fieldHeight())
                : new LinearLayout.LayoutParams(0, WRAP_CONTENT, 86);
        params.leftMargin = ui.dp(6);
        row.addView(field, params);
        if (!(field instanceof CheckBox)) field.setPadding(ui.dp(3), ui.dp(3), ui.dp(3), ui.dp(3));
        if (compact) addUnit(row, unit);
    }

    private void addUnit(LinearLayout row, String unit) {
        TextView suffix = ui.text(row, unit, MUTED, 13);
        suffix.setPadding(ui.dp(4), 0, 0, 0);
        int units = (int)Math.ceil(suffix.getPaint().measureText(ui.getString(R.string.s_kwh).trim())) + ui.dp(6);
        suffix.setLayoutParams(new LinearLayout.LayoutParams(units, WRAP_CONTENT));
    }

    private TextView[] comparison(LinearLayout parent, String title) {
        LinearLayout row = ui.row(parent);
        row.setBaselineAligned(false);
        TextView label = ui.text(row, title, WHITE, 13);
        label.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        if (title.equals(ui.getString(R.string.s_current))) help(label, R.string.s_set_the_charger_manually);
        label.setBackgroundColor(FIELD);
        label.setPadding(ui.dp(3), ui.dp(6), ui.dp(5), ui.dp(6));
        label.setLayoutParams(new LinearLayout.LayoutParams(0, MATCH_PARENT, 1.34f));
        TextView[] cells = new TextView[3];
        for (int i = 0; i < cells.length; i++) {
            TextView cell = cells[i] = ui.text(row, "-", BLUE, 14);
            cell.setGravity(Gravity.CENTER);
            cell.setPadding(ui.dp(2), ui.dp(6), ui.dp(2), ui.dp(6));
            if (i == 1) cell.setBackgroundColor(0xff204956);
            cell.setLayoutParams(new LinearLayout.LayoutParams(0, MATCH_PARENT, 1f));
        }
        cells[1].setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        return cells;
    }

    private TextView value(LinearLayout parent, String title) {
        TextView v = new TextView(ui);
        v.setTextColor(BLUE);
        v.setTextSize(16);
        v.setAutoSizeTextTypeUniformWithConfiguration(10, 16, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        GradientDrawable frame = ui.round(0x00000000, 7);
        frame.setStroke(Math.max(1, ui.dp(1)), 0xff657395);
        v.setBackground(frame);
        pair(parent, title, v, ui.getString(R.string.s_kwh).trim(), 0);
        return v;
    }

    private void input(LinearLayout p, String key, String label, String fallback, String unit, int hint) {
        EditText edit = new EditText(ui);
        edit.setTextColor(WHITE);
        edit.setTextSize(16);
        edit.setMinHeight(fieldHeight());
        if (key.endsWith("Steps")) {
            edit.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
            edit.setMaxLines(5);
        } else {
            edit.setSingleLine();
            edit.setSelectAllOnFocus(true);
            if (key.equals("phases")) {
                edit.setKeyListener(android.text.method.DigitsKeyListener.getInstance("13"));
                edit.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(1)});
            } else if (key.equals("hours")) {
                edit.setHint("0:00");
                edit.setKeyListener(android.text.method.DigitsKeyListener.getInstance("0123456789.,:"));
                edit.setRawInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            } else {
                edit.setKeyListener(android.text.method.DigitsKeyListener.getInstance("0123456789.,"));
                edit.setRawInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
            }
        }
        if (key.equals("limit")) edit.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        if (!ui.autoInput(key)) edit.setText(prefs.getString(key, fallback));
        pair(p, label, edit, key.endsWith("Steps") ? null : unit, hint);
        inputs.put(key, edit);
    }

    private final List<ForegroundColorSpan> currentErrors = new ArrayList<>();

    private void highlightCurrents(double limit) {
        Editable text = inputs.get("ampSteps").getText();
        for (ForegroundColorSpan span : currentErrors) text.removeSpan(span);
        currentErrors.clear();
        Planner.markInvalidCurrents(text, limit, (from, to) -> {
            ForegroundColorSpan span = new ForegroundColorSpan(0xffff6464);
            text.setSpan(span, from, to, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            currentErrors.add(span);
        });
    }

    private void border(TextView v, boolean error) {
        GradientDrawable bg = ui.round(NAVY, 7);
        bg.setStroke(Math.max(1, ui.dp(1)), error ? 0xffff4545 : 0xff657395);
        v.setBackground(bg);
        invalid |= error;
    }

    private void pickTime() {
        LocalTime base = departureTime != null ? departureTime : LocalTime.now().plusHours(1);
        new TimePickerDialog(ui, (clock, hour, minute) -> {
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime chosen = now.toLocalDate().atTime(hour, minute);
            setDeparture(chosen.isAfter(now) ? chosen : chosen.plusDays(1));
        }, base.getHour(), base.getMinute(), true).show();
    }

    private void pickDate() {
        LocalDateTime now = LocalDateTime.now();
        LocalTime selected = departureTime;
        LocalDate today = now.toLocalDate();
        String[] days = new String[3];
        for (int i = 0; i < days.length; i++) days[i] = today.plusDays(i).format(dayFormat);
        ArrayAdapter<String> options = new ArrayAdapter<String>(ui, android.R.layout.simple_list_item_1, days) {
            @Override public boolean areAllItemsEnabled() { return false; }
            @Override public boolean isEnabled(int i) { return i > 0 || selected.isAfter(now.toLocalTime()); }
            @Override public View getView(int i, View recycled, android.view.ViewGroup parent) {
                View item = super.getView(i, recycled, parent);
                item.setEnabled(isEnabled(i));
                item.setAlpha(isEnabled(i) ? 1f : 0.4f);
                return item;
            }
        };
        new AlertDialog.Builder(ui).setAdapter(options, (dialog, i) ->
                setDeparture(today.plusDays(i).atTime(selected))).show();
    }

    private void setDeparture(LocalDateTime chosen) {
        ZoneId zone = ZoneId.systemDefault();
        if (zone.getRules().getValidOffsets(chosen).size() != 1) {
            ui.message(ui.getString(R.string.s_clock_change_choose_another_time));
            return;
        }
        long millis = chosen.atZone(zone).toInstant().toEpochMilli();
        if (millis <= System.currentTimeMillis()) {
            ui.message(ui.getString(R.string.s_choose_a_future_time));
            return;
        }
        prefs.edit().putLong("depart", millis).remove("hours").apply();
        update();
    }

    private String raw(String key) { return inputs.get(key).getText().toString().trim(); }

    private double read(String key, double min, double max) {
        double v = Double.NaN;
        try {
            String s = raw(key);
            if (key.equals("hours") && s.matches("[0-9]{1,4}:[0-5][0-9]")) {
                int colon = s.indexOf(':');
                v = Integer.parseInt(s.substring(0, colon)) + Integer.parseInt(s.substring(colon + 1)) / 60.0;
            } else v = Planner.number(s);
        }
        catch (IllegalArgumentException ignored) { }
        boolean ok = v >= min && v <= max;
        border(inputs.get(key), !ok);
        return ok ? v : Double.NaN;
    }

    private String energy(double n) {
        return Double.isFinite(n) ? String.format(Locale.getDefault(), "%.2f", n) + (ui.getString(R.string.s_kwh)) : "—";
    }

    private String clock(long time) {
        return Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd.MM HH:mm"));
    }

    private String interval(long minutes) {
        return minutes / 60 + (ui.getString(R.string.s_h)) + minutes % 60 + (ui.getString(R.string.s_min));
    }

    private void update() {
        try{ updatePlan(); }
        finally{
            StringBuilder line=new StringBuilder(Instant.now().toString());
            inputs.forEach((k,v)->line.append(' ').append(k).append('=').append(Diagnostics.numeric(raw(k))));
            ui.diag.plan=line+" fastest="+maximum.isChecked()+" status="+(status.getVisibility()==View.VISIBLE?status.getText():"OK")
                +" capacity="+capacity.getText()+" needed="+needed.getText()+" amps="+amps[1].getText()+" delay="+pause[1].getText()
                +" start="+start[1].getText()+" duration="+duration[1].getText()+" end="+end[1].getText()+" forecast="+forecast[1].getText()+" grid="+grid[1].getText()+" battery="+battery[1].getText();
        }
    }
    private void updatePlan() {
        invalid = false;
        long now = System.currentTimeMillis();
        long fixed = prefs.getLong("depart", 0);
        Planner.Input p = new Planner.Input();
        if (fixed > 0) {
            p.hours = (fixed - now) / 3600000.0;
            border(inputs.get("hours"), false);
            EditText hours = inputs.get("hours");
            String remaining = String.format(Locale.US, "%.2f", Math.max(0, p.hours));
            if (!remaining.contentEquals(hours.getText())) {
                updatingHours = true;
                try { hours.setText(remaining); }
                finally { updatingHours = false; }
            }
        } else {
            p.hours = read("hours", 0.001, 8760);
        }
        border(date, fixed > 0 && fixed <= now);
        border(time, fixed > 0 && fixed <= now);
        long targetTime = fixed > 0 ? fixed : now + Math.round(p.hours * 3600000);
        ZonedDateTime departure = Instant.ofEpochMilli(targetTime).atZone(ZoneId.systemDefault());
        departureTime = Double.isFinite(p.hours) ? departure.toLocalTime().withSecond(0).withNano(0) : null;
        date.setEnabled(departureTime != null);
        date.setText(departureTime == null ? "—" : departure.format(dayFormat));
        time.setText(departureTime == null ? (ui.getString(R.string.s_time)) : departureTime.toString());
        p.soc = read("soc", 0, 100);
        p.target = read("target", 0, 100);
        p.nominalKwh = read("nominal", 0.01, 10000);
        p.soh = read("soh", 0.01, 100);
        double usable = p.nominalKwh * p.soh / 100;
        capacity.setText(number(usable));
        needed.setText(number(usable * Math.max(0, p.target - p.soc) / 100));
        p.volts = read("volts", 1, 1000);
        double phases = read("phases", 1, 3);
        if (phases != 1 && phases != 3) border(inputs.get("phases"), true);
        p.phases = (int) phases;
        p.pf = read("pf", 0.001, 1);
        p.lossPct = read("loss", 0, 99.99);
        p.circuitAmps = read("limit", 0.01, 1000);
        p.ampSteps = raw("ampSteps");
        p.delaySteps = raw("delaySteps");
        boolean badAmps = false, badDelay = false;
        try { Planner.currents(p.ampSteps, Double.isNaN(p.circuitAmps) ? 1000 : p.circuitAmps); }
        catch (IllegalArgumentException e) { badAmps = true; }
        try { Planner.steps(p.delaySteps, true); }
        catch (IllegalArgumentException e) { badDelay = true; }
        highlightCurrents(p.circuitAmps);
        border(inputs.get("ampSteps"), badAmps);
        border(inputs.get("delaySteps"), badDelay);
        boolean enabled = !badDelay && !p.delaySteps.isEmpty();
        maximum.setEnabled(enabled);
        ((View) maximum.getParent()).setAlpha(enabled ? 1f : 0.6f);
        maximum.setChecked(enabled && prefs.getBoolean("fastest", false));
        p.fastest = maximum.isChecked();
        ((View) pause[0].getParent().getParent()).setVisibility(p.fastest ? View.VISIBLE : View.GONE);
        ((View) forecast[0].getParent()).setVisibility(p.target < 100 ? View.VISIBLE : View.GONE);
        for (TextView[] row : new TextView[][]{amps, pause, start, duration, end, forecast, grid, battery})
            for (TextView cell : row) {
                cell.setText("-");
                cell.setTextColor(cell == amps[1] ? LIME : BLUE);
            }
        status.setVisibility(View.VISIBLE);
        status.setTextColor(ALERT);
        if (invalid) {
            status.setText(badAmps ? (ui.getString(R.string.s_enter_charger_currents_within_the_line))
                    : (ui.getString(R.string.s_check_the_fields_outlined_in_red)));
            return;
        }
        try {
            Planner.Result r = Planner.calculate(p);
            if (r.done || !r.possible) {
                grid[1].setText(energy(r.gridKwh));
                battery[1].setText(energy(r.batteryKwh));
            }
            if (r.done) {
                status.setTextColor(LIME);
                status.setText(ui.getString(R.string.s_target_already_reached));
            } else if (!r.possible) {
                status.setText(ui.getString(R.string.s_not_enough_time_adjust_the_departure));
            } else {
                status.setVisibility(View.GONE);
                showPlan(1, r, now, p);
                showPlan(0, Planner.calculate(p, -1), now, p);
                showPlan(2, Planner.calculate(p, 1), now, p);
            }
        } catch (IllegalArgumentException e) { status.setText(fixed > 0 && fixed <= now ? R.string.s_choose_a_future_time : R.string.s_invalid_values); }
    }

    private void showPlan(int i, Planner.Result r, long now, Planner.Input p) {
        if (r == null) return;
        amps[i].setText(BigDecimal.valueOf(r.amps).stripTrailingZeros().toPlainString() + (ui.getString(R.string.s_a)));
        pause[i].setText(interval(r.delayMinutes()));
        start[i].setText(clock(r.startMillis(now)));
        duration[i].setText(interval(r.durationMinutes()));
        end[i].setText(clock(r.finishMillis(now)));
        if (!r.possible) {
            amps[i].setTextColor(0xffff4545);
            duration[i].setTextColor(0xffff4545);
            end[i].setTextColor(0xffff4545);
        }
        if (!r.possible) end[i].append(ui.getString(R.string.s_ntoo_late));
        if (p.target < 100) {
            double atDeparture = Planner.forecast(p, r.delayHours, r.amps);
            forecast[i].setText(String.format(Locale.getDefault(), "%.1f%% (+%.1f)", atDeparture, atDeparture - p.soc));
        }
        grid[i].setText(energy(r.gridKwh));
        battery[i].setText(energy(r.batteryKwh));
    }
}

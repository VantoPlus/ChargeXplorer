// Copyright (c) 2026 VantoPlus
// SPDX-License-Identifier: MIT
package io.github.vantoplus.chargexplorer;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** One screen at a time. Drafts and journals belong to the selected local vehicle. */
public final class Dashboard extends Activity {
    static final int WHITE = 0xfff7f9ff, MUTED = 0xffbcc8e6, LIME = 0xffe2ff50;
    static final int NAVY = 0xff0c1226, CARD = 0xff171f38, FIELD = 0xff263251;
    static final int ALERT = 0xffffa8ba, BLUE = 0xff9fafff;
    private int language;
    private int languageIndex(){return language;}

    @Override protected void attachBaseContext(Context base) {
        SharedPreferences prefs = base.getSharedPreferences("profiles", MODE_PRIVATE);
        language = Language.index(prefs.getString("language",null),
                prefs.getBoolean("ru",prefs.contains("active") && !prefs.contains("language")));
        android.content.res.Configuration config = new android.content.res.Configuration();
        config.setLocale(Locale.forLanguageTag(Language.TAGS[language]));
        super.attachBaseContext(base.createConfigurationContext(config));
    }

    private String[] pages(){return new String[]{getString(R.string.s_current_calculation), getString(R.string.s_charge), getString(R.string.s_history), getString(R.string.s_insights), getString(R.string.s_settings)};}
    private String modelLabel(){return model()==0?getString(R.string.s_manual):MODELS[model()];}
    private static final int EXPORT = 11, NOTICES = 12;
    private SharedPreferences profiles;
    private String vehicle;
    SharedPreferences draft;
    private LinearLayout body, results;
    private ScrollView resultScroll;
    private int page;
    private Journal.Session exporting;
    private Journal journal;
    private final List<Button> tabs = new ArrayList<>();
    private final Map<String, EditText> readings = new HashMap<>();

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        profiles = getSharedPreferences("profiles", MODE_PRIVATE);
        if (!profiles.contains("language"))
            profiles.edit().putString("language",Language.TAGS[language]).apply();
        vehicle = profiles.getString("active", "starter");
        LinearLayout shell = column();
        shell.setBackgroundColor(NAVY);
        LinearLayout header = row(shell);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(16), dp(6), dp(12), dp(4));
        ImageView logo = image(R.drawable.cx_logo, "ChargeXplorer");
        header.addView(logo, new LinearLayout.LayoutParams(dp(wide() ? 214 : 135), dp(42)));
        planTitle = text(header, "", WHITE, wide() ? 20 : 13);
        planTitle.setTypeface(Typeface.DEFAULT_BOLD);
        planTitle.setGravity(Gravity.CENTER);
        planTitle.setLayoutParams(new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        text(header, AppInfo.VERSION, MUTED, 14);
        HorizontalScrollView nav = new HorizontalScrollView(this);
        nav.setHorizontalScrollBarEnabled(false);
        nav.setFillViewport(true);
        shell.addView(nav);
        LinearLayout strip = new LinearLayout(this);
        strip.setPadding(dp(10), 0, dp(10), 0);
        nav.addView(strip);
        for (int i = 0; i < pages().length; i++) {
            final int tab = i;
            tabs.add(button(strip, pages()[i], () -> open(tab)));
        }
        strip.addView(new Space(this), new LinearLayout.LayoutParams(0, 1, 1));
        button(strip, getString(R.string.s_quit), this::finishAndRemoveTask);
        ScrollView viewport = new ScrollView(this);
        body = column();
        body.setPadding(dp(8), 0, dp(8), dp(16));
        viewport.addView(body);
        LinearLayout panes = row(shell);
        panes.setLayoutParams(new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        panes.addView(viewport, new LinearLayout.LayoutParams(0, MATCH_PARENT, dualInputs() ? 65 : 56));
        resultScroll = new ScrollView(this);
        results = column();
        results.setPadding(0, 0, dp(8), dp(16));
        resultScroll.addView(results);
        panes.addView(resultScroll, new LinearLayout.LayoutParams(0, MATCH_PARENT, dualInputs() ? 35 : 44));
        captureActions = row(shell);
        captureActions.setGravity(Gravity.CENTER);
        setContentView(shell);
        int initial=saved==null?0:saved.getInt("tab");
        if(saved==null) try{if(book(vehicle).active()!=null) initial=1;}catch(IOException ignored){}
        if(saved!=null){reportName=saved.getString("cxReport");saving=reportName!=null;}
        select(vehicle, initial>=pages().length?0:initial);
        if (saved != null && saved.containsKey("exportId")) {
            restoreExport(saved.getString("exportVehicle"), saved.getLong("exportId"));
        }
        if (saved == null) followNotice(getIntent());
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", page);
        if(reportName!=null) out.putString("cxReport",reportName);
        if (exporting != null) {
            out.putLong("exportId", exporting.first().time);
            out.putString("exportVehicle", profiles.getString("exportVehicle", vehicle));
        }
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        followNotice(intent);
    }

    private void followNotice(Intent intent) {
        String id = intent.getStringExtra("journal");
        if (id != null && vehicles().contains(id)) select(id, 1);
    }

    private Set<String> vehicles() {
        return new LinkedHashSet<>(profiles.getStringSet("ids", Collections.singleton("starter")));
    }

    private String name(String id) {
        return profiles.getString("label." + id, getString(R.string.s_my_ev));
    }

    private void chooseVehicle() {
        List<String> ids = new ArrayList<>(vehicles());
        Collections.sort(ids, Comparator.comparing(this::name, String.CASE_INSENSITIVE_ORDER));
        List<String> labels = new ArrayList<>();
        for (String id : ids) labels.add(name(id) + (vehicle.equals(id) ? "  ✓" : ""));
        labels.add(getString(R.string.s_add_vehicle));
        new AlertDialog.Builder(this).setTitle(getString(R.string.s_vehicle_profiles))
            .setItems(labels.toArray(new String[0]), (dialog, i) -> {
                if (i < ids.size()) select(ids.get(i), page);
                else addVehicle();
            }).show();
    }

    private void addVehicle() {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint(getString(R.string.s_vehicle_name));
        new AlertDialog.Builder(this).setTitle(getString(R.string.s_new_local_profile)).setView(input)
            .setNegativeButton(getString(R.string.s_cancel), null).setPositiveButton(getString(R.string.s_add), (dialog, i) -> {
                String value = input.getText().toString().trim();
                if (value.isEmpty() || value.length() > 40) { message(getString(R.string.s_use_1_to_40_characters)); return; }
                Set<String> ids = vehicles();
                for (String id : ids) {
                    if (name(id).equalsIgnoreCase(value)) { message(getString(R.string.s_name_already_in_use)); return; }
                }
                String id = UUID.randomUUID().toString();
                ids.add(id);
                profiles.edit().putStringSet("ids", ids).putString("label." + id, value).apply();
                select(id, 0);
            }).show();
    }

    private void select(String id, int tab) {
        if(pending!=0) finishReport(pending,"profile switched");
        vehicle = id;
        profiles.edit().putString("active", id).apply();
        draft = getSharedPreferences("vehicle-" + id, MODE_PRIVATE);
        String key=id+"."+model();
        if(!key.equals(diagKey)){diag=new Diagnostics();diagKey=key;lastFile=null;}
        if(!draft.contains("nominal") && draft.contains("log.nominal"))
            draft.edit().putString("nominal",draft.getString("log.nominal","")).apply();
        journal = null;
        reconnect();
        open(tab);
    }

    private Journal book(String id) throws IOException {
        return new Journal(new File(getFilesDir(), "records"), id);
    }

    private TextView planTitle;
    private LinearLayout captureActions;
    private void open(int tab) {
        page = tab;
        planTitle.setText(tab == 0 ? getString(R.string.s_plan_title) : "");
        captureActions.removeAllViews();
        captureActions.setVisibility(View.GONE);
        getWindow().getDecorView().clearFocus();
        live.clear();
        edited.clear();
        status=null;
        snapshot=null;
        readings.clear();
        body.removeAllViews();
        results.removeAllViews();
        boolean split = tab == 0 && wide();
        resultScroll.setVisibility(split ? View.VISIBLE : View.GONE);
        resultScroll.scrollTo(0, 0);
        for (int i = 0; i < tabs.size(); i++) {
            Button b = tabs.get(i);
            b.setSelected(i == page);
            b.setBackground(round(i == page ? LIME : CARD, 12));
            b.setTextColor(i == page ? NAVY : WHITE);
        }
        tabs.get(page).post(() -> {
            Button b = tabs.get(page);
            b.requestRectangleOnScreen(new android.graphics.Rect(0, 0, b.getWidth(), b.getHeight()), true);
        });
        try {
            if (model()!=0 && tab==4)
                status=text(body,state,BLUE,14);
            if (tab == 0) {
                PlanForm plan=new PlanForm(this, body, split ? results : body);
                for(String key:Arrays.asList("soc","soh")) bind(key,plan.inputs.get(key));
            }
            else if (tab == 4) about();
            else {
                if (journal == null) journal = book(vehicle);
                if (tab == 1) logCharge(journal.active());

                if (tab == 2) history(journal.history());
                if (tab == 3) body.addView(Charts.insights(this, journal.history()));
            }
        } catch (IOException e) {
            text(body, getString(R.string.s_could_not_read_this_journal_your), ALERT, 16);
        }
        display();
        top();
    }

    private void top() {
        ScrollView scroll = (ScrollView) body.getParent();
        scroll.post(() -> scroll.scrollTo(0, 0));
    }

    int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    boolean dualInputs() {
        android.content.res.Configuration config = getResources().getConfiguration();
        return config.screenWidthDp >= 960 * Math.max(1f, config.fontScale);
    }
    boolean wide() {
        return getResources().getConfiguration().screenWidthDp >=
            620 * getResources().getConfiguration().fontScale;
    }
    GradientDrawable round(int color, int radius) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(radius));
        return bg;
    }
    LinearLayout column() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        return p;
    }
    LinearLayout row(LinearLayout parent) {
        LinearLayout p = new LinearLayout(this);
        parent.addView(p, MATCH_PARENT, WRAP_CONTENT);
        return p;
    }
    LinearLayout card(LinearLayout parent, String heading) {
        LinearLayout p = column();
        GradientDrawable frame = round(CARD, 12);
        frame.setStroke(dp(1), FIELD);
        p.setBackground(frame);
        p.setPadding(dp(10), dp(6), dp(10), dp(6));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        params.topMargin = dp(8);
        parent.addView(p, params);
        if (!heading.isEmpty()) {
            TextView title = text(p, heading, WHITE, 15);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            title.setPadding(dp(5), 0, dp(5), 0);
            title.setBackground(round(CARD, 6));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
            int inset = title.getLineHeight() / 2;
            p.setBackground(new android.graphics.drawable.InsetDrawable(frame, 0, inset, 0, 0));
            p.setPadding(dp(10), 0, dp(10), dp(6));
            title.setLayoutParams(lp);
        }
        return p;
    }
    TextView text(LinearLayout parent, String value, int color, int size) {
        TextView t = new TextView(this);
        t.setTextColor(color);
        t.setTextSize(size);
        t.setPadding(0, dp(4), 0, dp(5));
        t.setText(value);
        parent.addView(t);
        return t;
    }
    Button button(LinearLayout parent, String title, Runnable action) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setText(title);
        b.setTextSize(15);
        b.setTextColor(LIME);
        b.setBackground(round(FIELD, 12));
        b.setPadding(dp(14), dp(7), dp(14), dp(7));
        b.setMinHeight(dp(48));
        b.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
        params.setMargins(dp(3), dp(4), dp(3), dp(4));
        parent.addView(b, params);
        return b;
    }
    ImageView image(int id, String alt) {
        ImageView v = new ImageView(this);
        v.setImageResource(id);
        v.setContentDescription(alt);
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        return v;
    }

    /** Group fields in pairs on wide head units and stack on narrow screens. */
    final class Fields {
        private final LinearLayout panel;
        private LinearLayout line;
        Fields(LinearLayout panel) { this.panel = panel; }
        EditText add(String title, String initial, boolean list) {
            if (line == null || line.getChildCount() >= (wide() ? 2 : 1)) line = row(panel);
            LinearLayout box = column();
            LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1);
            layout.setMargins(line.getChildCount() == 0 ? 0 : dp(8), 0, 0, dp(2));
            line.addView(box, layout);
            TextView label = text(box, title, MUTED, 14);
            EditText edit = new EditText(Dashboard.this);
            edit.setId(View.generateViewId());
            edit.setSaveEnabled(false);
            label.setLabelFor(edit.getId());
            edit.setSingleLine();
            edit.setTextSize(17);
            edit.setInputType(list ? InputType.TYPE_CLASS_TEXT :
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
            if (!list) {
                edit.setKeyListener(android.text.method.DigitsKeyListener.getInstance("0123456789.,+-"));
                edit.setRawInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
                        | InputType.TYPE_NUMBER_FLAG_SIGNED);
            }
            edit.setTextColor(WHITE);
            edit.setText(initial);
            edit.setMinHeight(dp(48));
            GradientDrawable focused = round(FIELD, 9);
            focused.setStroke(dp(2), LIME);
            android.graphics.drawable.StateListDrawable background =
                    new android.graphics.drawable.StateListDrawable();
            background.addState(new int[]{android.R.attr.state_focused}, focused);
            background.addState(new int[0], round(FIELD, 9));
            edit.setBackground(background);
            edit.setPadding(dp(10), dp(6), dp(10), dp(6));
            box.addView(edit, list ? MATCH_PARENT : dp(136), WRAP_CONTENT);
            return edit;
        }
    }
    static void onText(TextView input, Runnable change) {
        input.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
            public void afterTextChanged(Editable s) { change.run(); }
        });
    }

    private String validation(IllegalArgumentException error) {
        String reason = String.valueOf(error.getMessage());
        for (int id : new int[]{R.string.s_enter_soc, R.string.s_use_1_or_3_phases,
                R.string.s_meter_cannot_be_negative, R.string.s_final_reading_must_exceed_initial_reading})
            if (reason.equals(getString(id))) return reason;
        switch (reason) {
            case "Invalid tariff.": return getString(R.string.s_bad_rate);
            case "Overlapping charge.": return getString(R.string.s_overlap);
            case "Samples must be in chronological order.": return getString(R.string.s_order);
            case "Enter a decimal number.": case "Number out of range.": return getString(R.string.s_check_number);
            case "SOC must be between 0 and 100.": return getString(R.string.s_soc_range);
            case "SOH must be above 0 and at most 100.": return getString(R.string.s_soh_range);
            case "Check meter end.": return getString(R.string.s_final_reading_must_exceed_initial_reading);
            case "Enter a positive meter difference.": case "Enter a positive meter difference or leave it blank.":
                return getString(R.string.s_meter_positive);
            case "Check temperatures in Celsius.": case "Check battery temperature order.": return getString(R.string.s_temp_check);
            case "Nominal capacity must be positive.": return getString(R.string.s_check_capacity);
            case "Supply current must be positive.": case "Voltage must be positive.": return getString(R.string.s_power_positive);
            case "Check odometer.": return getString(R.string.s_check_odo);
            case "Check energy counters.": return getString(R.string.s_energy_check);
            default: return getString(R.string.s_invalid_values);
        }
    }

    void message(String value) { Toast.makeText(this, value, Toast.LENGTH_LONG).show(); }
    static String format(String pattern, Object... args) { return String.format(Locale.US, pattern, args); }
    static String number(double x) { return Double.isFinite(x) ? format("%.2f", x) : "—"; }
    private String time(long millis) {
        return DateTimeFormatter.ofPattern("dd MMM yyyy · HH:mm", Locale.forLanguageTag(Language.TAGS[language]))
            .withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(millis));
    }

    private long captured, captureTick;
    private boolean manualTime;
    private EditText recordDate, recordClock;
    private ZoneId recordZone;

    private void timeFields(LinearLayout panel, boolean start, List<Journal.Session> history) {
        recordZone = ZoneId.systemDefault();
        ZonedDateTime now = Instant.ofEpochMilli(captured).atZone(recordZone);
        LinearLayout row = row(panel);
        recordDate = stampField(row, R.string.s_date, now.format(RecordTime.DATE), "0123456789.");
        recordClock = stampField(row, R.string.s_time, now.format(RecordTime.TIME), "0123456789:");
        recordDate.setOnClickListener(v -> {
            LocalDate initial;
            try { initial = LocalDate.parse(recordDate.getText(), RecordTime.DATE); }
            catch (DateTimeException e) { initial = now.toLocalDate(); }
            DatePickerDialog dialog = new DatePickerDialog(this, (view,y,m,d) ->
                    recordDate.setText(LocalDate.of(y,m+1,d).format(RecordTime.DATE)),
                    initial.getYear(), initial.getMonthValue()-1, initial.getDayOfMonth());
            dialog.getDatePicker().setMaxDate(System.currentTimeMillis());
            dialog.show();
        });
        recordClock.setOnClickListener(v -> {
            LocalTime initial;
            try { initial = LocalTime.parse(recordClock.getText(), RecordTime.TIME); }
            catch (DateTimeException e) { initial = now.toLocalTime(); }
            new TimePickerDialog(this, (view,h,m) -> recordClock.setText(LocalTime.of(h,m).format(RecordTime.TIME)),
                    initial.getHour(), initial.getMinute(), true).show();
        });
        Runnable changed = () -> {
            manualTime = true;
            snapshot.clear();
            captureNote.setText(R.string.s_manual_time);
            if (start) suggestMeter(history);
        };
        onText(recordDate, changed);
        onText(recordClock, changed);
    }

    private EditText stampField(LinearLayout row, int label, String value, String digits) {
        LinearLayout part = column();
        row.addView(part, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        TextView caption = text(part, getString(label), MUTED, 14);
        EditText field = new EditText(this);
        field.setId(View.generateViewId());
        field.setSaveEnabled(false);
        caption.setLabelFor(field.getId());
        field.setSingleLine();
        field.setKeyListener(android.text.method.DigitsKeyListener.getInstance(digits));
        field.setText(value);
        field.setTextColor(WHITE);
        field.setTextSize(17);
        field.setMinHeight(dp(48));
        field.setSelectAllOnFocus(true);
        part.addView(field, MATCH_PARENT, WRAP_CONTENT);
        return field;
    }

    private long enteredTime() {
        return RecordTime.parse(recordDate.getText().toString(),recordClock.getText().toString(),recordZone);
    }

    private TextView captureNote;
    private Map<String,String> snapshot;
    private String decimal(double n){
        return Double.isFinite(n)?java.math.BigDecimal.valueOf(n).stripTrailingZeros().toPlainString():"";
    }
    EditText phaseChoice(LinearLayout parent,String initial) {
        return phaseChoice(parent,initial,false);
    }

    EditText phaseChoice(LinearLayout parent,String initial,boolean inline) {
        LinearLayout row=parent;
        if(inline){
            row=new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            parent.addView(row,MATCH_PARENT,WRAP_CONTENT);
        }
        TextView label=text(row,getString(R.string.s_ac_phases),MUTED,14);
        if(inline) label.setLayoutParams(new LinearLayout.LayoutParams(0,WRAP_CONTENT,1));
        RadioGroup group=new RadioGroup(this);
        group.setOrientation(LinearLayout.HORIZONTAL);
        if(inline) row.addView(group,WRAP_CONTENT,WRAP_CONTENT);
        else parent.addView(group);
        EditText value=new EditText(this);
        value.setText("3".equals(initial)?"3":"1");
        for(String count:new String[]{"1","3"}){
            RadioButton option=new RadioButton(this);
            option.setId(View.generateViewId());
            option.setSaveEnabled(false);
            option.setText(count);
            option.setTextColor(WHITE);
            option.setMinWidth(dp(inline?48:80));
            if(inline){
                option.setMinHeight(dp(48));
                option.setContentDescription(label.getText()+" "+count);
                group.addView(option,WRAP_CONTENT,WRAP_CONTENT);
            }else group.addView(option);
            if(count.contentEquals(value.getText())) group.check(option.getId());
            option.setOnClickListener(v->value.setText(count));
        }
        return value;
    }

    private void linkCapacity(){
        EditText nominal=readings.get("nominal"), soh=readings.get("soh"), usable=readings.get("usable");
        boolean[] changing={false};
        Runnable refresh=()->{
            if(changing[0]) return;
            changing[0]=true;
            try{
                double capacity=value("nominal")*value("soh")/100;
                usable.setText(Double.isFinite(capacity)?number(capacity):"");
            }catch(IllegalArgumentException e){usable.setText("");}
            finally{changing[0]=false;}
        };
        onText(nominal,refresh);
        onText(soh,refresh);
        onText(usable,()->{
            if(changing[0]) return;
            changing[0]=true;
            try{
                double percent=value("usable")/value("nominal")*100;
                soh.setText(Double.isFinite(percent)?format("%.6f",percent):"");
            }catch(IllegalArgumentException e){soh.setText("");}
            finally{changing[0]=false;}
        });
        refresh.run();
    }

    private void field(Fields group,String key,String title,String fallback){
        EditText edit=group.add(title,snapshot.getOrDefault(key,fallback),false);
        readings.put(key,edit);
        onText(edit,()->{if(!applying) edited.add(key);});
    }
    private double value(String key){
        if (key.equals("session") || key.equals("mean")) {
            String reading = snapshot.get(key);
            return reading == null ? Double.NaN : Planner.number(reading);
        }
        String raw=readings.get(key).getText().toString().trim();
        return raw.isEmpty()?Double.NaN:Planner.number(raw);
    }
    private void logCharge(Journal.Session active){
        LinearLayout panel=card(body,active==null?getString(R.string.s_new_charge):getString(R.string.s_session_in_progress));
        if(active==null){
            CheckBox dc=new CheckBox(this);
            dc.setText(getString(R.string.s_dc_charging));
            dc.setTextColor(WHITE);
            dc.setChecked(draft.getBoolean("dc",false));
            panel.addView(dc);
            dc.setOnCheckedChangeListener((v,b)->draft.edit().putBoolean("dc",b).apply());
            button(panel,getString(R.string.s_capture_charge_start),()->capture(null,true));
        }else{
            text(panel,time(active.first().time)+" · "+active.setup.mode+" · SOC "+number(active.first().soc)+"%",BLUE,17);
            text(panel,getString(R.string.s_initial_meter_kwh)+number(active.setup.meterStart),WHITE,16);
            button(panel,getString(R.string.s_finish_charge),()->capture(active,true));
            button(panel,getString(R.string.s_add_reading),()->capture(active,false));
            body.addView(Charts.session(this,active));
        }
        text(panel,getString(R.string.s_while_parked_tap_at_the_time),MUTED,15);
    }
    private static final int[] TARIFF_LABELS = {
        R.string.s_no_tariff, R.string.s_own, R.string.s_fast, R.string.s_slow
    };
    private String currency() {
        return profiles.getString("currency", Language.CURRENCIES[language]);
    }
    private void currencySettings(LinearLayout parent) {
        LinearLayout row = row(parent);
        row.setGravity(Gravity.CENTER_VERTICAL);
        text(row, getString(R.string.s_currency)+"    ", WHITE, 16);
        EditText code = new EditText(this);
        code.setSingleLine();
        code.setSelectAllOnFocus(true);
        code.setContentDescription(getString(R.string.s_currency));
        code.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        code.setText(currency());
        code.setTextColor(LIME);
        code.setMinHeight(dp(48));
        row.addView(code, dp(106), WRAP_CONTENT);
        button(row, getString(R.string.s_save), () -> {
            try {
                String value = Language.currency(code.getText().toString());
                profiles.edit().putString("currency", value).apply();
                open(4);
                message(getString(R.string.s_currency)+" · "+value);
            } catch (IllegalArgumentException e) { code.setError(getString(R.string.s_three_letters)); }
        });
    }

    private Tariff.Type tariffType;
    private String billCurrency;
    private EditText rateInput, paidInput;
    private TextView billResult;
    private String rateKey(String unit, Tariff.Type type) { return "price."+unit+"."+type.name(); }
    private void tariffSettings(LinearLayout parent) {
        String unit=currency();
        text(parent,getString(R.string.s_rates)+" · "+getString(R.string.s_rate)+" · "+unit,BLUE,15);
        for (Tariff.Type type:Tariff.Type.values()) {
            if (type==Tariff.Type.NONE) continue;
            String key=rateKey(unit,type);
            String title=getString(TARIFF_LABELS[type.ordinal()]);
            LinearLayout line=row(parent);
            line.setGravity(Gravity.CENTER_VERTICAL);
            TextView label=text(line,title,WHITE,15);
            label.setLayoutParams(new LinearLayout.LayoutParams(0,WRAP_CONTENT,1));
            EditText price=new EditText(this);
            price.setSaveEnabled(false);
            price.setContentDescription(title);
            price.setSingleLine();
            price.setSelectAllOnFocus(true);
            price.setKeyListener(android.text.method.DigitsKeyListener.getInstance("0123456789.,"));
            price.setRawInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
            price.setTextColor(LIME);
            price.setMinHeight(dp(48));
            price.setText(draft.getString(key,""));
            line.addView(price,dp(116),WRAP_CONTENT);
            onText(price,()->{
                try {
                    double value=optional(price);
                    if (Double.isNaN(value)) draft.edit().remove(key).apply();
                    else {
                        if (!Double.isFinite(value) || value<0) throw new IllegalArgumentException();
                        draft.edit().putString(key,decimal(value)).apply();
                        if(!profiles.contains("currency")) profiles.edit().putString("currency",unit).apply();
                    }
                    price.setError(null);
                } catch (IllegalArgumentException e) { price.setError(getString(R.string.s_bad_rate)); }
            });
        }
    }
    private double optional(EditText field) {
        if(field==null || field.getText().toString().trim().isEmpty())return Double.NaN;
        return Planner.number(field.getText().toString());
    }
    private Tariff tariff() {
        return new Tariff(tariffType,tariffType==Tariff.Type.NONE?Double.NaN:optional(rateInput),
                optional(paidInput),false,billCurrency);
    }
    private void rememberTariff(SharedPreferences.Editor prefs,Tariff t) {
        prefs.putInt("tariffType",t.type.ordinal());
        if (!profiles.contains("currency") && (t.type!=Tariff.Type.NONE || Double.isFinite(t.paid)))
            profiles.edit().putString("currency",t.currency).apply();
    }
    private void billing(LinearLayout parent, Journal.Session active, List<Journal.Session> history) {
        Tariff initial=active==null?Tariff.NONE:active.tariff;
        billCurrency=initial.currency.isEmpty()?currency():initial.currency;
        tariffType=active==null?Tariff.Type.values()[draft.getInt("tariffType",0)]:initial.type;
        LinearLayout panel=card(parent,getString(R.string.s_tariff));
        String[] types=new String[TARIFF_LABELS.length];
        for(int i=0;i<types.length;i++)types[i]=getString(TARIFF_LABELS[i]);
        LinearLayout line=row(panel);
        line.setGravity(Gravity.CENTER_VERTICAL);
        final Button choose=button(line,types[tariffType.ordinal()]+"  ▾",()->{});
        LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)choose.getLayoutParams();
        lp.width=0;
        lp.weight=1;
        LinearLayout rates=column();
        line.addView(rates,new LinearLayout.LayoutParams(0,WRAP_CONTENT,1));
        rateInput=new Fields(rates).add(getString(R.string.s_rate)+" · "+billCurrency,
                active!=null ? decimal(initial.rate) : draft.getString(rateKey(billCurrency,tariffType),""),false);
        rates.setVisibility(tariffType==Tariff.Type.NONE?View.GONE:View.VISIBLE);
        TextView hint=text(panel,getString(R.string.s_rate_override),MUTED,13);
        hint.setVisibility(rates.getVisibility());
        paidInput=null;
        if(active!=null) {
            paidInput=new Fields(panel).add(getString(R.string.s_paid)+" · "+billCurrency,"",false);
            billResult=text(panel,"",LIME,17);
            text(panel,getString(R.string.s_energy_note),MUTED,14);
            Runnable update=()->billPreview(active);
            onText(rateInput,update);
            onText(paidInput,update);
            onText(readings.get("after"),update);
            update.run();
        }
        choose.setOnClickListener(v->new AlertDialog.Builder(this).setTitle(R.string.s_tariff)
            .setSingleChoiceItems(types,tariffType.ordinal(),(dialog,i)->{
                dialog.dismiss();
                if(i==tariffType.ordinal())return;
                tariffType=Tariff.Type.values()[i];
                choose.setText(types[i]+"  ▾");
                rates.setVisibility(i==0?View.GONE:View.VISIBLE);
                hint.setVisibility(rates.getVisibility());
                rateInput.setText(active!=null && initial.type==tariffType?
                        decimal(initial.rate):draft.getString(rateKey(billCurrency,tariffType),""));
                if(active==null) suggestMeter(history);
                else billPreview(active);
            }).show());
        if(active==null)suggestMeter(history);
    }
    private void suggestMeter(List<Journal.Session> history) {
        if (edited.contains("before")) return;
        String next = "";
        try {
            if (tariffType!=Tariff.Type.FAST && tariffType!=Tariff.Type.SLOW)
                next = decimal(Journal.suggestionBefore(history,manualTime?enteredTime():captured));
        } catch (DateTimeException ignored) { /* partial date */ }
        applying=true;
        try { readings.get("before").setText(next); }
        finally { applying=false; }
    }
    private String costLabel(Tariff t,double energy) {
        double cost=t.cost(energy);
        return Double.isFinite(cost)?getString(R.string.s_cost)+"  "+number(cost)+" "+t.currency:"";
    }
    private void billPreview(Journal.Session active) {
        try {
            Tariff t=tariff();
            double before=active.setup.meterStart, after=value("after");
            boolean estimate=Double.isNaN(after);
            double kwh=estimate?t.inferredKwh():Double.isFinite(before)?Journal.difference(before,after):after;
            String result=costLabel(t,kwh);
            if(Double.isFinite(kwh)) {
                result+="\n"+getString(R.string.s_from_grid)+decimal(kwh)+getString(R.string.s_kwh);
                if(estimate){
                    result+="\n"+getString(R.string.s_estimated_meter);
                    if(Double.isFinite(before))result+="  "+decimal(java.math.BigDecimal.valueOf(before)
                            .add(java.math.BigDecimal.valueOf(kwh)).doubleValue())+getString(R.string.s_kwh);
                } else if(Double.isFinite(t.paid) && t.rate>0){
                    result+="\n"+getString(R.string.s_calculated)+"  "+number(t.inferredKwh())+getString(R.string.s_kwh);
                }
            }
            billResult.setText(result.trim());
        } catch(IllegalArgumentException e) { billResult.setText(validation(e)); }
    }

    private void capture(Journal.Session active,boolean endpoint){
        boolean start=active==null,finish=!start && endpoint,dc=draft.getBoolean("dc",false);
        captured=System.currentTimeMillis();
        manualTime=false;
        boolean fromNotes=active!=null && draft.getLong("manualStart",-1)==active.first().time;
        captureTick=SystemClock.elapsedRealtime();
        snapshot=!fromNotes && captureTick-received<15000?new HashMap<>(last):new HashMap<>();
        List<Journal.Session> history;
        try{history=journal.history();}catch(IOException e){message(getString(R.string.s_journal_error));return;}
        body.removeAllViews();
        status=null;
        LinearLayout main=body, side=body;
        if (wide() && endpoint) {
            LinearLayout layout=row(body);
            main=column();
            side=column();
            layout.addView(main,new LinearLayout.LayoutParams(0,WRAP_CONTENT,1.35f));
            LinearLayout.LayoutParams right=new LinearLayout.LayoutParams(0,WRAP_CONTENT,1f);
            right.leftMargin=dp(8);
            layout.addView(side,right);
        }
        LinearLayout p=card(main,start?getString(R.string.s_start_stamp):finish?getString(R.string.s_end_stamp):
                time(captured)+" · "+getString(R.string.s_reading));
        timeFields(p,start,history);
        captureNote=text(p,model()==0 || fromNotes?getString(R.string.s_enter_manually):snapshot.isEmpty()?getString(R.string.s_no_fresh_adb_data_enter_readings):
            getString(R.string.s_adb_readings_captured_check_values),BLUE,15);
        Fields f=new Fields(p);
        field(f,"soc",finish?getString(R.string.s_final_soc_alt):"SOC, %","");
        String health=draft.getString("soh","");
        if(active!=null && Double.isFinite(active.first().soh)) health=decimal(active.first().soh);
        if(!start) field(f,"soh","SOH, %",health);
        if(start){
            field(f,"before",getString(R.string.s_external_meter_reading_kwh),"");
            field(f,"amps",getString(R.string.s_actual_charging_current_a),draft.getString(dc?"dc.amps":"log.amps",""));
            field(f,"volts",getString(R.string.s_actual_voltage_v),dc?draft.getString("dc.volts",""):draft.getString("log.volts",draft.getString("volts","230")));
            if(!dc) {
                readings.put("phases",phaseChoice(p,draft.getString("log.phases",draft.getString("phases","1"))));
                f=new Fields(p);
            }
            field(f,"nominal",getString(R.string.s_nominal_capacity_kwh),draft.getString("nominal",""));
            field(f,"soh","SOH, %",health);
            field(f,"usable",getString(R.string.s_actual_capacity_kwh),"");
            linkCapacity();
        }else if(finish){
            if(Double.isFinite(active.setup.meterStart)){
                field(f,"after",getString(R.string.s_final_meter_kwh),"");
                text(p,getString(R.string.s_starting_reading)+decimal(active.setup.meterStart),BLUE,15);
            }else field(f,"after",getString(R.string.s_meter_difference_for_session_kwh),"");
        }
        if(endpoint)billing(side,active,history);
        captureActions.setVisibility(View.VISIBLE);
        Button save=button(captureActions,start?getString(R.string.s_save_start):finish?getString(R.string.s_save_and_finish):getString(R.string.s_save_reading),()->record(active,finish));
        save.setBackground(round(LIME,12));
        save.setTextColor(NAVY);
        Button cancel=button(captureActions,getString(R.string.s_cancel),()->open(1));
        if(!wide()){
            for(Button b:new Button[]{save,cancel}){
                LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)b.getLayoutParams();
                lp.width=0;
                lp.weight=b==save?2:1;
                b.setPadding(dp(4),dp(6),dp(4),dp(6));
            }
        }
        Fields q=new Fields(card(wide() && endpoint?side:body,getString(R.string.s_recorded_conditions)));
        field(q,"remaining",getString(R.string.s_energy_in_battery_kwh),"");
        field(q,"odo",getString(R.string.s_odometer_km),"");
        field(q,"min",getString(R.string.s_battery_min_c),"");
        field(q,"max",getString(R.string.s_battery_max_c),"");
        field(q,"outside",getString(R.string.s_outside_c),"");
        field(q,"total",getString(R.string.s_total_consumption_kwh),"");
        top();
    }
    private void record(Journal.Session active,boolean finish){
        if(active==null && edited.contains("usable") && !readings.get("usable").getText().toString().isEmpty()){
            try{
                if(!(value("usable")>0 && value("usable")<=value("nominal") && value("soh")>0))
                    throw new IllegalArgumentException();
            }catch(IllegalArgumentException e){
                readings.get("usable").setError(getString(R.string.s_check_capacity));
                return;
            }
        }
        boolean start=active==null;
        try{
            if(!Double.isFinite(value("soc"))) throw new IllegalArgumentException(getString(R.string.s_enter_soc));
            long stamp = manualTime ? enteredTime() : captured;
            if (stamp < 0 || stamp > System.currentTimeMillis()) { message(getString(R.string.s_future)); return; }
            if (active != null && stamp <= active.last().time) { message(getString(R.string.s_order)); return; }
            Journal.Sample sample=new Journal.Sample(stamp,value("soc"),value("soh"),value("min"),value("mean"),value("max"),
                value("outside"),value("odo"),origin(),value("total"),value("session"),value("remaining"),
                snapshot.containsKey("session") && !edited.contains("session"));
            Journal.Session result;
            SharedPreferences.Editor prefs=draft.edit();
            if(start){
                boolean dc=draft.getBoolean("dc",false);
                double phases=dc?0:value("phases");
                if(!dc && phases!=1 && phases!=3) throw new IllegalArgumentException(getString(R.string.s_use_1_or_3_phases));
                if(value("before")<0) throw new IllegalArgumentException(getString(R.string.s_meter_cannot_be_negative));
                Journal.Setup setup=new Journal.Setup(dc?"DC":"AC",value("nominal"),(int)phases,value("volts"),value("amps"),value("before"));
                Tariff t=tariff();
                result=journal.start(setup,sample,t);
                rememberTariff(prefs,t);
                if (manualTime) prefs.putLong("manualStart",stamp);
                else prefs.remove("manualStart");
                prefs.putString("nominal",decimal(setup.nominal));
                if(!dc) prefs.putString("log.phases",decimal(phases));
                for(String key:new String[]{"amps","volts"}) if(Double.isFinite(value(key))) prefs.putString((dc?"dc.":"log.")+key,decimal(value(key)));
            }else if(finish){
                double before=active.setup.meterStart,after=value("after");
                if(Double.isFinite(after) && after<=(Double.isFinite(before)?before:0))
                    throw new IllegalArgumentException(getString(R.string.s_final_reading_must_exceed_initial_reading));
                Tariff t=tariff();
                result=journal.finish(sample,Double.isFinite(before)?Journal.difference(before,after):after,t);
                rememberTariff(prefs,t);
            }else result=journal.add(sample);
            if(finish) prefs.remove("manualStart");
            if(Double.isFinite(sample.soh)) prefs.putString("soh",decimal(sample.soh));
            prefs.apply();
            if(finish){
                getSystemService(NotificationManager.class).cancel(vehicle,1);
                open(2);
                detail(result);
            }else{
                open(1);
                if(start) notifyActive();
            }
        }catch(DateTimeException e){message(getString(R.string.s_bad_stamp));}
        catch(IllegalArgumentException e){message(validation(e));}
        catch(IOException e){message(getString(R.string.s_journal_write_failed));}
    }

    private void history(List<Journal.Session> entries) {
        LinearLayout group = card(body, getString(R.string.s_charging_history));
        if (entries.isEmpty()) {
            text(group, getString(R.string.s_log_a_session_to_see_its), MUTED, 16);
            button(group, getString(R.string.s_log_charge), () -> open(1));
            return;
        }
        LinearLayout filters = row(group);
        LinearLayout list = column();
        group.addView(list);
        for (String mode : new String[]{"All", "AC", "DC"}) {
            button(filters, mode.equals("All")?getString(R.string.s_all):mode, () -> {
                draft.edit().putString("filter", mode).apply();
                populate(list, entries, mode);
            });
        }
        populate(list, entries, draft.getString("filter", "All"));
    }

    private void populate(LinearLayout list, List<Journal.Session> sessions, String filter) {
        list.removeAllViews();
        text(list, (filter.equals("All")?getString(R.string.s_all_sessions):filter), BLUE, 15);
        for (Journal.Session s : sessions) {
            if (!filter.equals("All") && !filter.equals(s.setup.mode)) continue;
            String loss = Double.isFinite(s.lossPercent()) ? number(s.lossPercent()) + getString(R.string.s_loss) : getString(R.string.s_no_estimate);
            button(list, time(s.first().time) + "   " + s.setup.mode + "\n" +
                    number(s.first().soc) + "% → " + number(s.last().soc) + "%   ·   " +
                    (s.complete() ? loss : getString(R.string.s_open)) +
                    (costLabel(s.tariff,s.meterKwh).isEmpty()?"":"   ·   "+costLabel(s.tariff,s.meterKwh)), () -> detail(s));
        }
        if (list.getChildCount() == 1) text(list, getString(R.string.s_no_matching_sessions), MUTED, 16);
    }

    private void detail(Journal.Session s) {
        body.removeAllViews();
        button(body, getString(R.string.s_history_alt), () -> open(2));
        LinearLayout p = card(body, s.setup.mode + "   ·   " + time(s.first().time)
                + (s.complete() ? "   →   " + time(s.last().time) : ""));
        text(p, number(s.first().soc) + "% → " + number(s.last().soc) + "%   ·   " +
                Long.toString(Math.round((s.last().time - s.first().time) / 60000.0)) + getString(R.string.s_min), WHITE, 18);
        if (s.tariff.type!=Tariff.Type.NONE || Double.isFinite(s.tariff.paid)) {
            text(p,getString(R.string.s_tariff)+" · "+getString(TARIFF_LABELS[s.tariff.type.ordinal()])+
                    (Double.isFinite(s.tariff.rate)?"   "+decimal(s.tariff.rate)+" "+s.tariff.currency+"/"+getString(R.string.s_kwh).trim():""),BLUE,16);
            text(p,costLabel(s.tariff,s.meterKwh),LIME,20);

        }
        if (Double.isFinite(s.first().total) || Double.isFinite(s.last().total) || Double.isFinite(s.first().remaining)
                || Double.isFinite(s.last().remaining)) energy(p,s);
        text(p,getString(R.string.s_capacity)+number(s.setup.nominal)+getString(R.string.s_kwh)+
            "   ·   "+number(s.setup.volts)+getString(R.string.s_v)+"   ·   "+number(s.setup.amps)+getString(R.string.s_a),MUTED,15);
        if(!s.complete()) button(p,getString(R.string.s_continue),()->open(1));
        else {
            String unit=getString(R.string.s_kwh);
            text(p,(s.tariff.estimatedMeter?getString(R.string.s_estimated_meter)+"   ":getString(R.string.s_meter))+(Double.isFinite(s.setup.meterStart)?decimal(s.setup.meterStart):"—")+" → "+(Double.isFinite(s.meterEnd())?decimal(s.meterEnd()):"—")+
                "\n"+getString(R.string.s_from_grid)+number(s.meterKwh)+unit,WHITE,17);
            text(p,(s.hasEnergyPair()?getString(R.string.s_battery_gain_from_readings):
                getString(R.string.s_battery_gain_from_soc_and_soh))+number(s.batteryKwh())+unit,WHITE,17);
            if(Double.isFinite(s.lossPercent()))
                text(p,getString(R.string.s_loss_alt)+number(s.lossKwh())+unit+"  ·  "+number(s.lossPercent())+"%",LIME,20);
            else if(s.meterKwh<s.batteryKwh() || (s.hasEnergyPair() && s.last().remaining<=s.first().remaining))
                text(p,getString(R.string.s_inconsistent_readings_check_interval_and_meters),ALERT,16);
            else text(p,getString(R.string.s_loss_requires_grid_energy_and_either),MUTED,15);
            boolean absolute=Double.isFinite(s.setup.meterStart);
            EditText correction=new Fields(p).add(absolute?getString(R.string.s_final_meter_kwh_alt):
                getString(R.string.s_session_meter_difference_kwh),"",false);
            button(p, getString(R.string.s_update_meter_energy), () -> {
                try { double v=Planner.number(correction.getText().toString());
                    detail(journal.setMeter(s,absolute?Journal.difference(s.setup.meterStart,v):v)); }
                catch (IllegalArgumentException e) { message(validation(e)); }
                catch (IOException e) { message(getString(R.string.s_could_not_update_this_record)); }
            });
        }
        button(p, getString(R.string.s_export_readings_as_csv), () -> export(s));
        body.addView(Charts.session(this, s));
        LinearLayout points = card(body, getString(R.string.s_recorded_conditions));
        for (Journal.Sample q : s.points) {
            text(points, time(q.time) + "   ·   " + number(q.soc) + "% SOC   ·   " +
                    number(q.soh) + "% SOH", BLUE, 15);
            text(points, getString(R.string.s_battery) + number(q.min) + " / " +
                    number(q.mean) + " / " + number(q.max) + getString(R.string.s_c_min_mean_max_noutside) +
                    number(q.outside) + " °C   ·   " + number(q.odo) + " km", MUTED, 14);
        }
        top();
    }

    private void export(Journal.Session s) {
        exporting = s;
        profiles.edit().putString("exportVehicle", vehicle).apply();
        Intent pick = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("text/csv").putExtra(Intent.EXTRA_TITLE, "ChargeXplorer-" + s.first().time + ".csv");
        try { startActivityForResult(pick, EXPORT); }
        catch (ActivityNotFoundException e) { exporting = null; message(getString(R.string.s_no_document_picker_available)); }
    }

    private void restoreExport(String id, long start) {
        if (!vehicles().contains(id)) return;
        try {
            for (Journal.Session item : book(id).history()) {
                if (item.first().time == start) { exporting = item; return; }
            }
        } catch (IOException ignored) { exporting = null; }
    }

    @Override protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        if(code==REPORT){saveReport(result,data);return;}
        if (code != EXPORT) return;
        Journal.Session snapshot = exporting;
        exporting = null;
        if (result != RESULT_OK) return;
        if (snapshot == null || data == null || data.getData() == null) {
            message(getString(R.string.s_export_unavailable_reopen_the_session_and));
            return;
        }
        Uri destination = data.getData();
        new Thread(() -> {
            try {
                OutputStream stream = getContentResolver().openOutputStream(destination, "wt");
                if (stream == null) throw new IOException();
                try (Writer writer = new BufferedWriter(new OutputStreamWriter(stream, StandardCharsets.UTF_8))) {
                    Journal.export(snapshot, writer);
                }
                runOnUiThread(() -> message(getString(R.string.s_csv_saved)));
            } catch (IOException | RuntimeException error) {
                runOnUiThread(() -> message(getString(R.string.s_unable_to_save_csv)));
            }
        }, "csv-export").start();
    }

    // The notice only reopens a manual journal. It never starts a polling service.
    private void notifyActive() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, NOTICES);
            return;
        }
        try {
            NotificationManager manager = getSystemService(NotificationManager.class);
            manager.createNotificationChannel(new NotificationChannel("journal", getString(R.string.s_open_sessions),
                    NotificationManager.IMPORTANCE_LOW));
            Intent target = new Intent(this, Dashboard.class)
                    .setData(Uri.parse("chargexplorer://session/" + vehicle)).putExtra("journal", vehicle);
            PendingIntent action = PendingIntent.getActivity(this, 0, target,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Notification notice = new Notification.Builder(this, "journal")
                    .setSmallIcon(R.drawable.cx_notification).setContentIntent(action)
                    .setContentTitle(getString(R.string.s_chargexplorer_session_open))
                    .setContentText(getString(R.string.s_tap_to_add_a_reading_or)).setOnlyAlertOnce(true).build();
            manager.notify(vehicle, 1, notice);
        } catch (RuntimeException unavailable) {
            message(getString(R.string.s_session_saved_notification_unavailable));
        }
    }

    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (request == NOTICES && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
            try { if (journal != null && journal.active() != null) notifyActive(); }
            catch (IOException ignored) { message(getString(R.string.s_cannot_reopen_the_journal)); }
        }
    }

    private static final int REPORT=13;
    Diagnostics diag=new Diagnostics();
    private String diagKey;
    private volatile int pending;
    private int sequence;
    private boolean saving;
    private String reportName;
    private Button reportButton,compareButton,modeButton;
    private boolean comparing;
    private File lastFile;
    private boolean lastDownloaded;
    private boolean modern(){return draft.getBoolean("adbModern",false);}
    private void controls(boolean enabled){
        if(reportButton!=null)reportButton.setEnabled(enabled);
        if(compareButton!=null)compareButton.setEnabled(enabled);
        if(modeButton!=null)modeButton.setEnabled(enabled);
    }
    private void compare(){
        if(saving || model()==0)return;
        saving=comparing=true;
        controls(false);
        reportButton.setText(getString(R.string.s_testing_both_connections));
        int request=++sequence;
        pending=request;
        int ticket=++generation;
        LocalAdb old=connection;
        if(old!=null)try{old.close();}catch(IOException ignored){}
        state=getString(R.string.s_parked_adb_test);
        display();
        new Handler(Looper.getMainLooper()).postDelayed(()->{
            if(pending==request)finishReport(request,"dual test timeout after 35 s");
        },35000);
        new Thread(()->{
            StringBuilder summary=new StringBuilder("ADB comparison");
            for(boolean alt:new boolean[]{false,true}){
                LocalAdb test=new LocalAdb(alt);
                if(ticket!=generation)return;
                connection=test;
                if(ticket!=generation){try{test.close();}catch(IOException ignored){}return;}
                String result=test.check(getFilesDir());
                summary.append("\n").append(result);
                runOnUiThread(()->{if(ticket==generation)diag.init(result);});
            }
            runOnUiThread(()->{if(ticket==generation)finishReport(request,summary.toString());});
        },"CX-compare").start();
    }
    private String deviceInfo(){
        Debug.MemoryInfo mem=new Debug.MemoryInfo();
        Debug.getMemoryInfo(mem);
        StringBuilder b=new StringBuilder("\n[Device / process] ");
        b.append(Build.MANUFACTURER).append(" ").append(Build.MODEL)
          .append(" display=").append(getResources().getDisplayMetrics())
          .append(" uptime_ms=").append(SystemClock.elapsedRealtime())
          .append(" PSS_KiB=").append(mem.getTotalPss()).append(" native_bytes=").append(Debug.getNativeHeapAllocatedSize())
          .append(" storage_free=").append(getFilesDir().getUsableSpace())
          .append(" notifications=").append(getSystemService(NotificationManager.class).areNotificationsEnabled());
        if(Build.VERSION.SDK_INT>=30)try{
            List<ApplicationExitInfo> exits=getSystemService(ActivityManager.class).getHistoricalProcessExitReasons(getPackageName(),0,1);
            if(!exits.isEmpty()){
                ApplicationExitInfo e=exits.get(0);
                b.append("\nlast_exit=").append(Instant.ofEpochMilli(e.getTimestamp())).append(" reason=").append(e.getReason())
                 .append(" status=").append(e.getStatus()).append(" PSS_KiB=").append(e.getPss()).append(" RSS_KiB=").append(e.getRss());
            }else b.append(" last_exit=none");
        }catch(RuntimeException e){b.append(" last_exit=").append(e.getClass().getSimpleName());}
        return b.toString();
    }

    private void exportReport(){
        if(saving) return;
        saving=true;
        controls(false);
        reportButton.setText(getString(R.string.s_collecting_diagnostics));
        int request=++sequence;
        pending=request;
        if(model()==0){finishReport(request,"manual profile, ADB disabled");return;}
        reportButton.postDelayed(()->finishReport(request,"timeout after 20 s · "+state),20000);
    }
    private void resetReport(){
        saving=false;
        if(reportButton!=null){
            controls(true);
            reportButton.setText(getString(R.string.s_export_diagnostics_for_all_tabs));
        }
    }
    private void finishReport(int request,String result){
        if(request==0 || pending!=request) return;
        pending=0;
        boolean restore=comparing;
        comparing=false;
        Diagnostics owner=diag;
        String id=vehicle;
        String info="version="+AppInfo.VERSION+" code="+AppInfo.CODE+" Android="+Build.VERSION.RELEASE+" SDK="+Build.VERSION.SDK_INT+
            " locale="+Language.TAGS[languageIndex()]+" profile="+modelLabel()+" zone="+ZoneId.systemDefault()+
            "\nADB selected="+(model()==0?"disabled":LocalAdb.mode(modern()))+" savedPreference="+LocalAdb.mode(modern())+
            " state="+state+" last_poll_age_ms="+(last.isEmpty()?"—":Long.toString(SystemClock.elapsedRealtime()-received))+
            " last_values="+last+deviceInfo();
        String header=diag.snapshot(info,result,draft.getAll());
        if(restore && visible && !result.equals("profile switched"))reconnect();
        String name=ReportName.PREFIX+DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss",Locale.ROOT)
            .withZone(ZoneId.systemDefault()).format(Instant.now())+"-"+UUID.randomUUID().toString().substring(0,8)+".txt";
        new Thread(()->{
            File file=null;
            try{
                File folder=new File(getCacheDir(),"reports");
                if(!folder.isDirectory()&&!folder.mkdirs())throw new IOException();
                File[] prior=folder.listFiles();
                if(prior!=null)for(File item:prior)if(ReportProvider.valid(item.getName())&&item.lastModified()<System.currentTimeMillis()-86400000L)item.delete();
                file=new File(folder,name);
                boolean missing=false;
                try(Writer out=new BufferedWriter(new OutputStreamWriter(new FileOutputStream(file),StandardCharsets.UTF_8))){
                    out.write(header);
                    List<Journal.Session> sessions=null;
                    try{sessions=book(id).history();}
                    catch(IOException|RuntimeException error){
                        missing=true;
                        out.write("[Charge / History / Insights] journal error: "+error.getClass().getSimpleName()+"\n");
                    }
                    if(sessions!=null) Diagnostics.journal(out,sessions);
                    out.write("END ChargeXplorer diagnostics\n");
                }
                if(missing) runOnUiThread(()->message(getString(R.string.s_journal_unreadable_other_data_collected)));
                boolean downloaded=Build.VERSION.SDK_INT>=29 && downloads(file,name);
                File ready=file;
                runOnUiThread(()->{
                    resetReport();
                    if(owner!=diag || isFinishing() || isDestroyed())return;
                    lastFile=ready;lastDownloaded=downloaded;
                    if(visible)reportReady();
                });
            }catch(IOException|RuntimeException e){
                if(file!=null) file.delete();
                runOnUiThread(this::reportError);
            }
        },"CX-report").start();
    }
    private void reportReady(){
        File file=lastFile;
        if(file==null || !file.isFile()){message(getString(R.string.s_no_report_this_session));return;}
        String name=file.getName();
        new AlertDialog.Builder(this).setTitle(lastDownloaded?getString(R.string.s_saved_to_downloads):getString(R.string.s_temporary_report_ready))
            .setMessage(name+"\n"+file.length()+getString(R.string.s_bytes))
            .setNegativeButton(getString(R.string.s_close),null)
            .setNeutralButton(getString(R.string.s_save_as),(d,i)->pickReport(file,name))
            .setPositiveButton(getString(R.string.s_share),(d,i)->{
                Uri uri=ReportProvider.report(name);
                Intent send=new Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                send.setClipData(ClipData.newRawUri("ChargeXplorer",uri));
                try{startActivity(Intent.createChooser(send,getString(R.string.s_share_diagnostics)));}
                catch(RuntimeException e){message(getString(R.string.s_could_not_open_share_menu));}
            }).show();
    }
    private void copyReport(File file,Uri uri)throws IOException{
        try(InputStream in=new FileInputStream(file);OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
            if(out==null) throw new IOException();
            byte[] block=new byte[16384];
            for(int n;(n=in.read(block))!=-1;) out.write(block,0,n);
        }
    }
    private boolean downloads(File file,String name){
        ContentResolver cr=getContentResolver();
        Uri uri=null;
        try{
            ContentValues v=new ContentValues();
            v.put("_display_name",name);
            v.put("mime_type","text/plain");
            v.put("is_pending",1);
            uri=cr.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI,v);
            if(uri==null) return false;
            copyReport(file,uri);
            v.clear();v.put("is_pending",0);
            if(cr.update(uri,v,null,null)<1) throw new IOException();
            return true;
        }catch(IOException|RuntimeException e){
            if(uri!=null) try{cr.delete(uri,null,null);}catch(RuntimeException ignored){}
            return false;
        }
    }
    private void pickReport(File ready,String name){
        if(isFinishing() || isDestroyed())return;
        saving=true;controls(false);
        reportName=ready.getName();
        Intent pick=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("text/plain").putExtra(Intent.EXTRA_TITLE,name);
        try{startActivityForResult(pick,REPORT);}
        catch(RuntimeException e){reportName=null;reportError();}
    }
    private void reportError(){
        resetReport();
        message(getString(R.string.s_could_not_save_diagnostics));
    }
    private void saveReport(int result,Intent data){
        if(!ReportProvider.valid(reportName)){reportError();return;}
        File file=new File(new File(getCacheDir(),"reports"),reportName);
        reportName=null;
        if(result!=RESULT_OK){resetReport();return;}
        if(data==null || data.getData()==null){reportError();return;}
        new Thread(()->{
            try{
                copyReport(file,data.getData());
                runOnUiThread(()->{resetReport();message(getString(R.string.s_diagnostics_saved));});
            }catch(IOException|RuntimeException e){runOnUiThread(this::reportError);}

        },"CX-copy").start();
    }

    private void about() {
        LinearLayout settings = wide() ? row(body) : body;
        LinearLayout p = card(settings, getString(R.string.s_settings));
        button(p,getString(R.string.s_language)+" · "+getResources().getStringArray(R.array.languages)[languageIndex()],()->new AlertDialog.Builder(this)
            .setTitle(getString(R.string.s_language))
            .setSingleChoiceItems(R.array.languages,languageIndex(),(d,i)->{
                d.dismiss();
                if(i==languageIndex())return;
                profiles.edit().putString("language",Language.TAGS[i]).apply();
                recreate();
            }).show());
        currencySettings(p);
        tariffSettings(p);
        button(p,getString(R.string.s_vehicle_profiles)+" · "+name(vehicle),this::chooseVehicle);
        button(p,getString(R.string.s_configure_adb)+modelLabel(),this::settings);
        LinearLayout report=card(settings,getString(R.string.s_diagnostics));
        if(wide()) {
            p.setLayoutParams(new LinearLayout.LayoutParams(0,WRAP_CONTENT,1));
            LinearLayout.LayoutParams right=new LinearLayout.LayoutParams(0,WRAP_CONTENT,1);
            right.leftMargin=dp(8);
            report.setLayoutParams(right);
        }
        reportButton=button(report,getString(R.string.s_export_diagnostics_for_all_tabs),this::exportReport);
        modeButton=compareButton=null;
        if(model()!=0){
            modeButton=button(report,getString(R.string.s_connection)+(modern()?getString(R.string.s_alternative):getString(R.string.s_standard)),()->{
                new AlertDialog.Builder(this).setTitle(getString(R.string.s_adb_connection))
                    .setSingleChoiceItems(new String[]{getString(R.string.s_standard_5037_or_5555),
                        getString(R.string.s_alternative_5555_256_kib)},modern()?1:0,(d,i)->{
                            d.dismiss();draft.edit().putBoolean("adbModern",i==1).apply();reconnect();open(4);
                        }).show();
            });
            compareButton=button(report,getString(R.string.s_test_both_adb_modes_and_create),this::compare);
            text(report,getString(R.string.s_only_while_parked_uses_existing_access),MUTED,14);
        }
        button(report,getString(R.string.s_last_report_this_session),this::reportReady);
        controls(!saving);
        text(report,getString(R.string.s_one_txt_for_this_profile_including),MUTED,14);
        EditText capacity=new Fields(p).add(getString(R.string.s_nominal_battery_capacity_kwh),draft.getString("nominal",""),false);
        SharedPreferences local=draft;
        onText(capacity,()->{
            String raw=capacity.getText().toString().trim();
            try{
                if(!raw.isEmpty() && Planner.number(raw)<=0) throw new IllegalArgumentException();
                local.edit().putString("nominal",raw).apply();
                capacity.setError(null);
            }catch(IllegalArgumentException ex){capacity.setError(getString(R.string.s_check_capacity));}
        });
        p = card(body, "");
        p.addView(image(R.drawable.cx_logo, "ChargeXplorer"), MATCH_PARENT, dp(58));
        p.addView(image(R.drawable.studio_credit, "by VantoPlus"), MATCH_PARENT, dp(24));
        text(p, getString(R.string.s_plan_your_charge_track_your_energy), LIME, 18).setGravity(Gravity.CENTER);
        String version;
        try { version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; }
        catch (PackageManager.NameNotFoundException e) { version = "Development"; }
        text(p, getString(R.string.s_version) + version + "   ·   "+getString(R.string.s_mit_license), WHITE, 16);
        text(p, getString(R.string.s_optional_adb_uses_loopback_ports_5555), MUTED, 16);
        text(p, getString(R.string.s_publisher), WHITE, 18);
        p.addView(image(R.drawable.vp_logo, "VantoPlus. Fresh ideas. Practical solutions."), MATCH_PARENT, dp(64));
        button(p, getString(R.string.s_mit_license), () -> notice(getString(R.string.s_mit_license), R.raw.license));
        button(p, getString(R.string.s_brand_assets), () -> notice(getString(R.string.s_brand_assets), R.raw.branding));
    }

    private void notice(String title, int resource) {
        StringBuilder doc = new StringBuilder();
        try (BufferedReader lines = new BufferedReader(new InputStreamReader(
                getResources().openRawResource(resource), StandardCharsets.UTF_8))) {
            String line;
            while ((line = lines.readLine()) != null) doc.append(line).append('\n');
            new AlertDialog.Builder(this).setTitle(title).setMessage(doc).setPositiveButton(getString(R.string.s_close), null).show();
        } catch (IOException e) { message(getString(R.string.s_could_not_read_the_notice)); }
    }
    private static final String[] MODELS={"Manual","Song Plus EV 2023 · DiLink 4","Leopard 3 EV 2025 · DiLink 5"};
    private int model(){return draft.getInt("model",0);}
    private void settings(){
        new AlertDialog.Builder(this).setTitle(getString(R.string.s_adb_profile)+name(vehicle))
            .setSingleChoiceItems(new String[]{getString(R.string.s_manual),MODELS[1],MODELS[2]},model(),(d,i)->{
                d.dismiss();
                if(i==model()){if(i!=0 && !saving) reconnect(); return;}
                try {
                    if(i!=0 && model()!=0 && book(vehicle).active()!=null){
                        message(getString(R.string.s_finish_the_session_first)); return;
                    }
                    draft.edit().putInt("model",i).apply();
                    select(vehicle,page);
                }catch(IOException e){message(getString(R.string.s_journal_error));}
            }).show();
    }
    private void energy(LinearLayout panel,Journal.Session s){
        Journal.Sample a=s.first(),b=s.last();
        text(panel,getString(R.string.s_kwh_start_end)+
            "\n"+getString(R.string.s_total_consumption)+pair(a.total,b.total)+
            "\n"+getString(R.string.s_battery_energy)+pair(a.remaining,b.remaining),BLUE,16);
    }
    private String pair(double a,double b){
        return number(a)+" → "+number(b)+(b>=a?"   (+"+number(b-a)+")":b<a?getString(R.string.s_reset):"");
    }
    private final Map<String,EditText> live=new HashMap<>();
    private final Set<String> edited=new HashSet<>();
    private Map<String,String> last=Collections.emptyMap();
    private TextView status;
    private String state="";
    private boolean applying,visible;
    private long received;
    private volatile int generation;
    private volatile LocalAdb connection;
    boolean autoInput(String key){
        return model()!=0 && Arrays.asList("soc","soh","min","max","odo","outside","total","session").contains(key);
    }
    private void bind(String key,EditText field){
        if(!autoInput(key)) return;
        live.put(key,field);
        onText(field,()->{if(!applying) edited.add(key);});
    }
    private Journal.Source origin(){
        boolean auto=false,manual=false;
        for(String k:Arrays.asList("soc","soh","min","mean","max","odo","outside","total","session","remaining")){
            if(Double.isNaN(value(k))) continue;
            if(snapshot.containsKey(k) && !edited.contains(k)){
                auto=true;
            } else manual=true;
        }
        return !auto?Journal.Source.MANUAL:manual?Journal.Source.MIXED:Journal.Source.VEHICLE;
    }
    private void display(){
        if(status!=null) status.setText(modelLabel()+" · "+state);
        applying=true;
        try{
            live.forEach((key,field)->{
                if(edited.contains(key)) return;
                String v=last.getOrDefault(key,key.equals("soh") ? draft.getString("soh","") : "");
                if(!v.equals(field.getText().toString())) field.setText(v);
            });
        }finally{applying=false;}
    }
    @Override protected void onStart(){super.onStart();visible=true;reconnect();}
    @Override protected void onStop(){visible=false;if(pending!=0) finishReport(pending,"app backgrounded");reconnect();super.onStop();}
    private void reconnect(){
        int ticket=++generation;
        LocalAdb old=connection;
        if(old!=null) try{old.close();}catch(IOException ignored){}
        last=Collections.emptyMap();
        state=getString(R.string.s_adb_connecting);
        if(!visible || model()==0) return;
        display();
        boolean alt=modern();
        new Thread(()->watch(ticket,alt),"CX-local").start();
    }
    private void show(int ticket,long started,Map<String,String> values,String label){
        runOnUiThread(()->{
            if(ticket!=generation) return;
            last=values;
            state=label;
            received=started;
            if(snapshot!=null && !manualTime && !draft.contains("manualStart") && SystemClock.elapsedRealtime()-captureTick<=10000 && !values.isEmpty()){
                applying=true;
                try{
                    values.forEach((key,v)->{
                        if(!readings.containsKey(key) || edited.contains(key) || snapshot.containsKey(key)) return;
                        snapshot.put(key,v);
                        readings.get(key).setText(v);
                    });
                    if(!snapshot.isEmpty()) captureNote.setText(getString(R.string.s_adb_readings_received_check_values));
                }finally{applying=false;}
            }
            display();
        });
    }
    private String stage(LocalAdb link){
        if(link.stage.startsWith("GB") || link.stage.equals("ADB TLS")) return link.stage;
        switch(link.stage){
            case "port 5555":return getString(R.string.s_port_5555);
            case "authorization":return getString(R.string.s_authorization);
            case "handshake":return getString(R.string.s_handshake);
            case "reading autoservice":return getString(R.string.s_reading_autoservice);
            case "autoservice access denied":return getString(R.string.s_autoservice_access_denied);
            case "autoservice not found":return getString(R.string.s_autoservice_not_found);
            case "empty autoservice response":return getString(R.string.s_empty_autoservice_response);
            default:return getString(R.string.s_unknown_autoservice_response);
        }
    }
    private void watch(int ticket,boolean alt){
        while(generation==ticket){
            LocalAdb link=new LocalAdb(alt);
            try(LocalAdb active=link){
                if(generation!=ticket) return;
                connection=link;
                active.connect(getFilesDir());
                String init=link.trace.toString();
                runOnUiThread(()->{if(ticket==generation) diag.init(init);});
                while(generation==ticket){
                    long start=SystemClock.elapsedRealtime();
                    int request=pending;
                    Map<String,String> values=link.poll(request!=0);
                    String raw=link.words+" ms="+(SystemClock.elapsedRealtime()-start);
                    runOnUiThread(()->{if(ticket==generation) diag.poll(LocalAdb.mode(alt)+" "+link.route(),values,raw);});
                    if(SystemClock.elapsedRealtime()-start>10000) throw new IOException("poll timeout");
                    show(ticket,start,values,values.isEmpty()?getString(R.string.s_adb_connected)+stage(link):
                        "ADB "+link.route()+" · "+android.text.format.DateFormat.format("HH:mm:ss",System.currentTimeMillis())+
                        " · SOC "+values.getOrDefault("soc","—")+"% · SOH "+values.getOrDefault("soh","—")+
                        "% · "+values.getOrDefault("pack","—")+getString(R.string.s_v));
                    if(request!=0) runOnUiThread(()->{if(ticket==generation) finishReport(request,link.route()+" values="+values.size());});
                    for(int k=0;k<20 && generation==ticket && pending==0;k++) Thread.sleep(250);
                }
            }catch(Exception e){
                if(generation!=ticket) return;
                runOnUiThread(()->{
                    if(generation!=ticket) return;
                    String reason=stage(link)+" "+e.getClass().getSimpleName();
                    diag.fail(reason+" "+link.trace+" partial="+link.words+" at="+(e.getStackTrace().length>0?e.getStackTrace()[0]:"?"));
                    finishReport(pending,reason);
                });
                show(ticket,SystemClock.elapsedRealtime(),Collections.emptyMap(),"ADB · "+stage(link)+" · "+
                    (e instanceof java.net.SocketTimeoutException?getString(R.string.s_timeout):e.getClass().getSimpleName())+getString(R.string.s_retry_in_3_s));
                try{Thread.sleep(3000);}catch(InterruptedException stop){return;}
            }
        }
    }
}

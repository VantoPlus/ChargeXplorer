// Copyright (c) 2026 VantoPlus
// SPDX-License-Identifier: MIT
package io.github.vantoplus.chargexplorer;

import android.app.*;
import static io.github.vantoplus.chargexplorer.Journal.*;
import static java.lang.Double.*;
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

    private String[] pages(){return new String[]{getString(R.string.s_current_calculation), getString(R.string.s_charge), getString(R.string.s_history), getString(R.string.s_insights), getString(R.string.s_settings),getString(R.string.cx_system)};}
    private String modelLabel(){return model()==0?getString(R.string.s_manual):MODELS[model()];}
    private static final int EXPORT = 11, NOTICES = 12;
    private SharedPreferences profiles;
    private String vehicle;
    SharedPreferences draft;
    private LinearLayout body, results;
    private ScrollView resultScroll;
    private int page;

    private Journal journal;
    private final List<Button> tabs = new ArrayList<>();
    private final Map<String, EditText> readings = new HashMap<>();

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        profiles = getSharedPreferences("profiles", MODE_PRIVATE);
        if (!profiles.contains("active"))
            profiles.edit().putBoolean("setupPending",true).apply();
        if (!profiles.contains("language") && !profiles.getBoolean("setupPending",false))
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
        for (int i = 0; i < 4; i++) {
            final int tab = i;
            tabs.add(button(strip, pages()[i], () -> open(tab)));
        }
        strip.addView(new Space(this), new LinearLayout.LayoutParams(0, 1, 1));
        for(int i=4;i<6;i++){
            final int k=i;
            tabs.add(icon(strip,k==4?"⚙":"ⓘ",pages()[k],()->open(k)));
        }
        icon(strip,"⏻",getString(R.string.s_quit),this::finishAndRemoveTask);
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
        if (saved == null) followNotice(getIntent());
        if (profiles.getBoolean("setupPending",false)) {
            if (profiles.contains("language")) settings();
            else new AlertDialog.Builder(this).setTitle(R.string.s_language)
                .setSingleChoiceItems(R.array.languages,languageIndex(),(d,i)->{
                    d.dismiss();
                    profiles.edit().putString("language",Language.TAGS[i]).apply();
                    if(i==languageIndex()) settings();
                    else recreate();
                }).setOnCancelListener(d->finish()).show();
        }
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", page);
        if(reportName!=null) out.putString("cxReport",reportName);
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
        String capacity=draft.getString("nominal","");
        planTitle.setText((model()==0?name(vehicle):"BYD "+modelLabel().split(" · ")[0])+(capacity.isEmpty()?"":" - "+capacity+getString(R.string.s_kwh)));
        inDetail=false;
        captureActions.removeAllViews();
        captureActions.setVisibility(View.GONE);
        getWindow().getDecorView().clearFocus();
        live.clear();
        edited.clear();
        status=null;
        if(summary!=null&&previewAction!=null)summary.removeCallbacks(previewAction);
        summary=null;previewAction=null;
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
            else if(tab==4)about();
            else if(tab==5)systemInfo();
            else {
                if (journal == null) journal = book(vehicle);
                if (tab == 1) logCharge(journal.active());

                if(tab==2)overview(journal.history(),false);
                if(tab==3)overview(journal.history(),true);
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
        if (color == LIME) {
            t.setGravity(Gravity.CENTER);
            t.setBackgroundColor(0xff204956);
        }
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
        b.setTextColor(BLUE);
        b.setBackground(round(FIELD, 7));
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
            edit.setTextSize(16);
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
            outlineInput(edit);
            edit.setGravity(Gravity.CENTER);
            edit.setPadding(dp(3), dp(3), dp(3), dp(3));
            box.addView(edit, list ? MATCH_PARENT : dp(112), WRAP_CONTENT);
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

    private LinearLayout firstLine;
    private void timeFields(LinearLayout panel, boolean start, List<Journal.Session> history) {
        recordZone = ZoneId.systemDefault();
        ZonedDateTime now = Instant.ofEpochMilli(captured).atZone(recordZone);
        LinearLayout row = row(panel);
        firstLine=row;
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
            for(String k:Arrays.asList("remaining","total","session","mean"))if(!edited.contains(k)&&readings.containsKey(k))readings.get(k).setText("");
            captureNote.setText(R.string.s_manual_time);
            if (start) suggestMeter(history);
        };
        onText(recordDate, changed);
        onText(recordClock, changed);
    }

    private EditText stampField(LinearLayout row, int label, String value, String digits) {
        LinearLayout part = column();
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1);
        if (row.getChildCount() > 0) params.leftMargin = dp(8);
        row.addView(part, params);
        TextView caption = text(part, getString(label), MUTED, 14);
        EditText field = new EditText(this);
        field.setId(View.generateViewId());
        field.setSaveEnabled(false);
        caption.setLabelFor(field.getId());
        field.setSingleLine();
        field.setKeyListener(android.text.method.DigitsKeyListener.getInstance(digits));
        field.setText(value);
        field.setTextColor(WHITE);
        field.setTextSize(16);
        field.setGravity(Gravity.CENTER);
        field.setMinHeight(dp(48));
        field.setSelectAllOnFocus(true);
        outlineInput(field);
        field.setPadding(dp(3), dp(3), dp(3), dp(3));
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(value.length())});
        field.setWidth(dp(112));
        tint(field,true,false);onText(field,()->tint(field,false,false));
        part.addView(field, WRAP_CONTENT, WRAP_CONTENT);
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
    private String chargeMode="AC";
    private int site;
    private final List<String> lastPair=new ArrayList<>();
    private final Map<String,TextView> warnings=new HashMap<>();
    private String route(){return "."+chargeMode+site;}
    private String kind(String mode,int location){
        return mode+" "+(location==0?"":location==2?getString(R.string.cx_public):getString(R.string.cx_home)+
            (mode.equals("AC")?"/"+getString(R.string.cx_portable):""));
    }
    private List<Session> compatible(List<Session> list){
        List<Session> subset=new ArrayList<>();
        for(Session s:list)if(s.setup.site==site && s.setup.mode.equals(chargeMode))subset.add(s);
        return subset;
    }
    private Button icon(LinearLayout bar,String glyph,String title,Runnable run){
        Button b=button(bar,glyph,run);b.setTextSize(22);b.setContentDescription(title);
        b.setTooltipText(title);b.setMinWidth(dp(48));return b;
    }
    private LinearLayout part(LinearLayout row,float weight){
        LinearLayout c=column();row.addView(c,new LinearLayout.LayoutParams(0,WRAP_CONTENT,weight));return c;
    }
    private LinearLayout strip(LinearLayout panel){
        HorizontalScrollView h=new HorizontalScrollView(this);h.setFillViewport(true);panel.addView(h,MATCH_PARENT,WRAP_CONTENT);
        LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);h.addView(r);return r;
    }
    private void tint(EditText e,boolean auto,boolean error){
        GradientDrawable bg=round(NAVY,7);
        bg.setStroke(dp(auto||error?2:1),error?0xffff4949:auto?0xffffeaa4:0xff879abd);
        e.setBackground(bg);e.setPadding(dp(4),dp(3),dp(4),dp(3));
    }
    private static String group(double n){
        String s=Exchange.num(n);int i=s.indexOf('.');
        for(int j=(i<0?s.length():i)-3;j>0;j-=3)s=s.substring(0,j)+"\u202f"+s.substring(j);
        return s;
    }
    private double nominal(){return Exchange.number(draft.getString("nominal",""));}
    private void wire(String k,EditText e){
        if(k.equals("phases")){
            e.setKeyListener(android.text.method.DigitsKeyListener.getInstance("13"));
            e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(1)});
        }else e.setKeyListener(android.text.method.DigitsKeyListener.getInstance("0123456789.,+-\u202f "));
        if(k.equals("odo")&&e.length()>0)try{e.setText(group(Exchange.number(e.getText().toString())));}catch(Exception ignored){}
        tint(e,e.length()>0,false);
        TextView w=text((LinearLayout)e.getParent(),getString(R.string.cx_invalid),0xffff6262,12);
        w.setVisibility(View.GONE);warnings.put(k,w);
        onText(e,()->{
            tint(e,applying&&e.length()>0,false);w.setVisibility(View.GONE);
            if(!applying && Arrays.asList("volts","amps","power").contains(k)){
                lastPair.remove(k);
                if(e.length()>0)lastPair.add(k);
                while(lastPair.size()>2)lastPair.remove(0);
            }
        });
        e.setOnFocusChangeListener((v,focus)->{if(!focus)normalize(k);});
        e.setOnEditorActionListener((v,action,event)->{normalize(k);return false;});
    }
    private void setNumber(String k,double v,boolean auto){
        EditText e=readings.get(k);
        String s=k.equals("power")||k.equals("odo")?group(v):decimal(v);
        applying=true;
        try{if(!s.contentEquals(e.getText()))e.setText(s);tint(e,auto&&s.length()>0,false);}
        finally{applying=false;}
    }
    private void invalid(String k){
        tint(readings.get(k),false,true);warnings.get(k).setVisibility(View.VISIBLE);
    }
    private boolean normalize(String k){
        if(!readings.containsKey(k))return true;
        try{
            double n=value(k);
            if(isNaN(n))return !k.equals("soc")&&!k.equals("phases");
            if(k.equals("power")){
                n=Exchange.power(n);setNumber(k,n,!edited.contains(k));
            }
            if(k.equals("odo"))setNumber(k,n,!edited.contains(k));
            if(k.equals("outside")?(n< -70||n>70):k.equals("min")||k.equals("max")?
                (n< -60||n>120):n<0||k.equals("odo")&&n>3000000||k.equals("soc")&&n>100||
                k.equals("soh")&&(n==0||n>100)||k.equals("volts")&&(n<80||n>300)||
                k.equals("amps")&&(n<0.1||n>150)||k.equals("phases")&&n!=1&&n!=3||
                k.equals("station")&&n==0)throw new IllegalArgumentException();
            if(Arrays.asList("phases","amps","volts","power").contains(k)&&readings.containsKey("power")){
                double ph=value("phases"),u=value("volts"),i=value("amps"),p=value("power");
                String target=dependent(lastPair,u,i,p);
                if(target!=null){
                    double v=calc(target,ph,u,i,p);
                    if(isFinite(v)){
                        edited.remove(target);setNumber(target,v,true);warnings.get(target).setVisibility(View.GONE);
                        if(target.equals("power")&&(v<500||v>33000)||target.equals("amps")&&(v<0.1||v>150)||target.equals("volts")&&(v<80||v>300)){
                            invalid(target);return false;
                        }
                    }
                }
            }
            return true;
        }catch(IllegalArgumentException ex){invalid(k);return false;}
    }
    private static String dependent(List<String> pair,double u,double i,double p){
        if(pair.size()>=2)return !pair.contains("power")?"power":!pair.contains("amps")?"amps":"volts";
        if(pair.contains("power"))return isFinite(u)?"amps":isFinite(i)?"volts":null;
        return isFinite(u)&&isFinite(i)?"power":null;
    }
    private static double calc(String k,double ph,double u,double i,double p){
        double v=k.equals("volts")?p/(ph*i):k.equals("amps")?p/(ph*u):u*i*ph;
        return isFinite(v)?Math.rint(v*1000000)/1000000:NaN;
    }
    private boolean validateInputs(){
        View f=getCurrentFocus();if(f!=null)f.clearFocus();
        if(readings.containsKey("power")&&!normalize("phases"))return false;
        for(String k:readings.keySet()){
            if(!normalize(k)){invalid(k);return false;}
        }
        if(readings.containsKey("power")&&isFinite(value("power"))&&!isFinite(value("amps")*value("volts"))){invalid("power");return false;}
        if(value("min")>value("max")){invalid("max");return false;}
        return true;
    }
    private void box(LinearLayout row,String key,String label,String fallback){
        LinearLayout cell=part(row,1);
        field(new Fields(cell),key,label,fallback);
    }
    private void info(String title,String body){
        TextView t=new TextView(this);t.setPadding(dp(20),dp(12),dp(20),dp(12));t.setTextSize(16);
        t.setTextIsSelectable(true);t.setText(body);
        ScrollView v=new ScrollView(this);v.addView(t);
        new AlertDialog.Builder(this).setTitle(title).setView(v).setPositiveButton(android.R.string.ok,null).show();
    }
    private void field(Fields group,String key,String title,String fallback){
        EditText edit=group.add(title,snapshot.getOrDefault(key,fallback),false);
        readings.put(key,edit);
        wire(key,edit);
        onText(edit,()->{if(!applying) edited.add(key);});
    }
    private double value(String key){
        if(!readings.containsKey(key)) {
            String reading = snapshot==null?null:snapshot.get(key);
            return reading == null ? Double.NaN : Planner.number(reading);
        }
        String raw=readings.get(key).getText().toString().trim();
        return Exchange.number(raw);
    }
    private void logCharge(Journal.Session active){
        LinearLayout panel=card(body,active==null?getString(R.string.s_new_charge):getString(R.string.s_session_in_progress));
        if(active==null){
            text(panel,getString(R.string.cx_pick),WHITE,19);
            LinearLayout line=wide()?row(panel):panel;
            for(int i=0;i<2;i++){
                LinearLayout col=wide()?part(line,1):line;
                text(col,getString(i==0?R.string.cx_slow:R.string.cx_fast),i==0?BLUE:LIME,18);
                for(int k:new int[]{2,1}){
                    final String mode=i==0?"AC":"DC";
                    Button b=button(col,kind(mode,k),()->{site=k;chargeMode=mode;capture(null,true);});
                    b.setTextColor(WHITE);b.setMinHeight(dp(68));b.getLayoutParams().width=MATCH_PARENT;
                }
            }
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
        text(parent, getString(R.string.s_currency), MUTED, 14);
        button(parent, currency(), this::editCurrency);
    }

    private void outlineInput(EditText input) {
        GradientDrawable normal = round(NAVY, 8);
        normal.setStroke(Math.max(1, dp(1)), 0xff657395);
        GradientDrawable focused = round(NAVY, 8);
        focused.setStroke(dp(2), BLUE);
        android.graphics.drawable.StateListDrawable background =
                new android.graphics.drawable.StateListDrawable();
        background.addState(new int[]{android.R.attr.state_focused}, focused);
        background.addState(new int[0], normal);
        input.setBackground(background);
        input.setPadding(dp(6), dp(3), dp(6), dp(3));
    }

    private void editCurrency() {
        EditText code = new EditText(this);
        code.setSingleLine();
        code.setSelectAllOnFocus(true);
        code.setContentDescription(getString(R.string.s_currency));
        code.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        code.setText(currency());
        code.setTextColor(LIME);
        code.setMinHeight(dp(48));
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(R.string.s_currency)
                .setView(code).setNegativeButton(R.string.s_cancel, null)
                .setPositiveButton(R.string.s_save, null).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            try {
                String value = Language.currency(code.getText().toString());
                profiles.edit().putString("currency", value).apply();
                open(4);
                message(getString(R.string.s_currency)+" · "+value);
                dialog.dismiss();
            } catch (IllegalArgumentException e) { code.setError(getString(R.string.s_three_letters)); }
        });
    }

    private Tariff.Type tariffType;
    private boolean manualRate, selectingRate;
    private String billCurrency;
    private EditText rateInput, paidInput;
    private TextView billResult;
    private String rateKey(String unit, Tariff.Type type) { return "price."+unit+"."+type.name(); }
    private void tariffSettings(LinearLayout parent) {
        String unit=currency();
        text(parent,getString(R.string.s_rates)+" · "+getString(R.string.s_rate)+" · "+unit,BLUE,15);
        LinearLayout line=row(parent);
        line.setGravity(Gravity.BOTTOM);
        for (Tariff.Type type:Tariff.Type.values()) {
            if (type==Tariff.Type.NONE) continue;
            String key=rateKey(unit,type);
            String title=getString(TARIFF_LABELS[type.ordinal()]);
            LinearLayout box=column();
            LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,WRAP_CONTENT,1);
            if(line.getChildCount()>0) params.leftMargin=dp(8);
            line.addView(box,params);
            text(box,title,MUTED,14);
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
            outlineInput(price);
            box.addView(price,MATCH_PARENT,WRAP_CONTENT);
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
        double rate=optional(rateInput);
        Tariff.Type type=tariffType==Tariff.Type.NONE && Double.isFinite(rate)?Tariff.Type.OWN:tariffType;
        return new Tariff(type,rate,optional(paidInput),false,billCurrency);
    }
    private void rememberTariff(SharedPreferences.Editor prefs,Tariff t) {
        prefs.putInt("tariffType"+route(),tariffType.ordinal()).putBoolean("custom"+route(),manualRate)
            .putString("price"+route()+t.currency,decimal(t.rate));
        if (!profiles.contains("currency") && (t.type!=Tariff.Type.NONE || Double.isFinite(t.paid)))
            profiles.edit().putString("currency",t.currency).apply();
    }
    private void billing(LinearLayout parent, Journal.Session active, List<Journal.Session> history) {
        Tariff initial=active==null?Tariff.NONE:active.tariff;
        billCurrency=initial.currency.isEmpty()?currency():initial.currency;
        manualRate=active==null?draft.getBoolean("custom"+route(),false):draft.getLong("manualRateStart",-1)==active.first().time;
        tariffType=active==null ? Tariff.Type.values()[draft.getInt("tariffType"+route(),0)] : initial.type;
        LinearLayout panel=card(parent,getString(R.string.s_tariff));
        String[] types=new String[TARIFF_LABELS.length];
        for(int i=0;i<types.length;i++)types[i]=getString(TARIFF_LABELS[i]);
        LinearLayout line=row(panel);
        line.setGravity(Gravity.CENTER_VERTICAL);
        TextView label=text(line,getString(R.string.s_current_rate)+"\n"+billCurrency+"/"+getString(R.string.s_kwh).trim(),MUTED,14);
        label.setLayoutParams(new LinearLayout.LayoutParams(0,WRAP_CONTENT,1));
        rateInput=new EditText(this);
        rateInput.setId(View.generateViewId());
        label.setLabelFor(rateInput.getId());
        rateInput.setSaveEnabled(false);
        rateInput.setSingleLine();
        rateInput.setSelectAllOnFocus(true);
        rateInput.setKeyListener(android.text.method.DigitsKeyListener.getInstance("0123456789.,"));
        rateInput.setRawInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        rateInput.setTextSize(16);
        rateInput.setTextColor(WHITE);
        rateInput.setGravity(Gravity.CENTER);
        rateInput.setMinHeight(dp(48));
        outlineInput(rateInput);
        line.addView(rateInput,new LinearLayout.LayoutParams(0,WRAP_CONTENT,1));
        rateInput.setText(active!=null ? decimal(initial.rate) : manualRate?draft.getString("price"+route()+billCurrency,""):draft.getString(rateKey(billCurrency,tariffType),""));
        Button choose=button(line,"",()->{});
        choose.setPadding(dp(4),dp(5),dp(4),dp(5));
        choose.setTextSize(14);
        LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)choose.getLayoutParams();
        lp.width=0;
        lp.weight=1.35f;
        lp.leftMargin=dp(8);
        Runnable caption=()->choose.setText((manualRate?getString(R.string.s_custom_rate):types[tariffType.ordinal()])+"  ▾");
        caption.run();tint(rateInput,rateInput.length()>0,false);
        onText(rateInput,()->{
            if(selectingRate)return;
            tint(rateInput,false,false);manualRate=true;
            caption.run();
        });
        text(panel,getString(R.string.s_rate_override),MUTED,13);
        paidInput=null;
        if(active!=null && site==2){
            paidInput=readings.get("paid");
            text(panel,getString(R.string.s_energy_note),MUTED,12);
        }
        choose.setOnClickListener(v->new AlertDialog.Builder(this).setTitle(R.string.s_tariff)
            .setSingleChoiceItems(types,manualRate?-1:tariffType.ordinal(),(dialog,i)->{
                dialog.dismiss();
                tariffType=Tariff.Type.values()[i];
                selectingRate=true;
                try { rateInput.setText(draft.getString(rateKey(billCurrency,tariffType),"")); }
                finally { selectingRate=false; }
                manualRate=false;
                caption.run();
                if(active==null) suggestMeter(history);
                tint(rateInput,rateInput.length()>0,false);
            }).show());
        if(active==null)suggestMeter(history);
    }
    private void suggestMeter(List<Journal.Session> history) {
        if (!readings.containsKey("before") || edited.contains("before")) return;
        String next = "";
        try {
            if (tariffType!=Tariff.Type.FAST && tariffType!=Tariff.Type.SLOW)
                next = decimal(Journal.suggestionBefore(compatible(history),manualTime?enteredTime():captured));
        } catch (DateTimeException ignored) { /* partial date */ }
        applying=true;
        try { readings.get("before").setText(next); }
        finally { applying=false; }
    }
    private LinearLayout summary;
    private Runnable previewAction;
    private void later(){
        if(summary!=null&&previewAction!=null){summary.removeCallbacks(previewAction);summary.postDelayed(previewAction,180);}
    }
    private void switchType(){
        Map<String,String> values=new HashMap<>();
        for(String key:Arrays.asList("soc","soh","odo","min","max","outside","before"))if(readings.containsKey(key))values.put(key,readings.get(key).getText().toString());
        String d=recordDate.getText().toString(),t=recordClock.getText().toString();
        boolean changed=manualTime;
        Set<String> manual=new HashSet<>(edited);
        new AlertDialog.Builder(this).setTitle(R.string.cx_pick).setItems(types(),(dialog,i)->{
            chargeMode=i<2?"AC":"DC";site=i%2==0?2:1;
            capture(null,true);
            if(changed){recordDate.setText(d);recordClock.setText(t);}
            applying=true;
            try{values.forEach((k,v)->{if(readings.containsKey(k)){
                EditText e=readings.get(k);e.setText(v);tint(e,!manual.contains(k)&&!v.isEmpty(),false);
            }});edited.addAll(manual);}
            finally{applying=false;}
        }).show();
    }
    private String[] types(){return new String[]{kind("AC",2),kind("AC",1),kind("DC",2),kind("DC",1)};}
    private Session finished(Session active,Sample end){
        Tariff t=tariff();Setup x=active.setup;
        double station=value("station"),grid=NaN;
        if(site==2){
            if(isNaN(station)&&t.paid>0&&t.rate>0){station=t.inferredKwh();t=t.withEstimate(true);}
        }else{
            double before=x.meterStart,after=value("after");
            if(isFinite(before))grid=Journal.difference(before,after);
            else if(site==0)grid=after;
        }
        List<Sample> ps=new ArrayList<>(active.points);ps.add(end);
        return new Session(null,x,ps,true,grid,t,station);
    }
    private void preview(Session s){
        if(snapshot==null||summary==null||!summary.isAttachedToWindow()&&summary.getParent()==null)return;
        summary.removeAllViews();
        try{
            Sample end=new Sample(manualTime?enteredTime():captured,value("soc"),value("soh"),NaN,NaN,NaN,NaN,NaN,Source.MANUAL,NaN,NaN,value("remaining"),false);
            if(end.time<=s.last().time)throw new IllegalArgumentException();
            totals(summary,finished(s,end));
        }catch(RuntimeException e){text(summary,getString(R.string.s_invalid_values),ALERT,14);}
    }
    private String pct(double v){return isFinite(v)?number(v)+" %":"—";}
    private String kwh(double v){return isFinite(v)?number(v)+getString(R.string.s_kwh):"—";}
    private String cost(Session s){return isFinite(s.cost())?number(s.cost())+" "+s.tariff.currency:"—";}
    private String duration(Session s){
        long m=(s.last().time-s.first().time)/60000;
        return m<60?m+getString(R.string.s_min):format("%d:%02d",m/60,m%60);
    }
    private String stage(int i){return getString(i==0?R.string.cx_grid:i==1?R.string.cx_from:R.string.cx_to);}
    private String missing(){return getString(R.string.cx_partial);}
    private void helpLabel(LinearLayout p,String title,String desc){
        TextView t=text(p,title+"  ⓘ",BLUE,14);t.setMinHeight(dp(34));
        t.setOnClickListener(v->info(title,desc));
    }
    private void metric(LinearLayout line,String title,String result,String desc){
        LinearLayout p=part(line,1);
        helpLabel(p,title,desc);
        text(p,result,LIME,17);
    }
    private String method(Session s,int i,boolean soc){
        double a=s.input(i),b=s.output(i,soc);
        String prefix=i==2?getString(R.string.cx_station):soc?
            getString(R.string.s_plan_nominal)+" × SOH × ΔSOC\n"+decimal(s.setup.nominal)+" × "+pct(s.health())+" × "+pct(s.last().soc-s.first().soc):
            getString(R.string.s_energy_in_battery_kwh)+"\n"+number(s.last().remaining)+" − "+number(s.first().remaining);
        return prefix+"\n= "+kwh(b)+"\n\n"+stage(i)+"\n"+(isFinite(s.loss(i,soc))?
            kwh(a)+" − "+kwh(b)+" = "+kwh(a-b)+"\n("+number(a)+" − "+number(b)+") / "+number(a)+" × 100 ≈ "+pct(s.pct(i,soc)):
            missing()+" · "+kwh(a)+" → "+kwh(b));
    }
    private void totals(LinearLayout p,Session s){
        LinearLayout h=row(p);
        text(part(h,1),getString(R.string.cx_summary),WHITE,16);
        String delta=decimal(s.first().soc)+" → "+decimal(s.last().soc)+" %";
        helpLabel(h,"SOC  "+delta+" ("+format("%+.1f",s.last().soc-s.first().soc)+" %)",decimal(s.last().soc)+" − "+decimal(s.first().soc)+" = "+pct(s.last().soc-s.first().soc));
        LinearLayout r=row(p);
        metric(r,getString(R.string.s_duration),duration(s),time(s.first().time)+" → "+time(s.last().time)+"\n"+duration(s));
        boolean pub=s.setup.site==2;
        String how=s.tariff.estimatedMeter?getString(R.string.s_estimated_meter)+"\n"+number(s.tariff.paid)+" / "+number(s.tariff.rate):
            pub?getString(R.string.cx_receipt):number(s.meterEnd())+" − "+number(s.setup.meterStart);
        metric(r,stage(pub?1:0),kwh(s.billed()),how+" = "+kwh(s.billed()));
        metric(r,getString(R.string.s_cost),cost(s),(isFinite(s.tariff.paid)?getString(R.string.s_paid):kwh(s.billed())+" × "+decimal(s.tariff.rate))+" = "+cost(s));
        if(s.tariff.estimatedMeter)text(p,getString(R.string.s_estimated_meter),BLUE,13);
        LinearLayout labels=row(p);
        text(part(labels,1),getString(R.string.s_loss_title),MUTED,14);
        for(boolean soc:new boolean[]{false,true})helpLabel(part(labels,1),soc?"SOC/SOH":getString(R.string.cx_car),method(s,pub?1:0,soc));
        for(int i:new int[]{2,1,0}){
            if(i==2&&!isFinite(s.station+s.meterKwh)||i==1&&!isFinite(s.station)&&!pub||i==0&&pub)continue;
            LinearLayout line=row(p);
            helpLabel(part(line,1),stage(i),method(s,i,false)+(i==2?"":"\n\n"+method(s,i,true)));
            for(boolean soc:new boolean[]{false,true}){
                if(i==2&&soc)break;
                TextView v=text(part(line,i==2?2:1),isFinite(s.loss(i,soc))?kwh(s.loss(i,soc))+" · "+pct(s.pct(i,soc)):"—",i==2?WHITE:soc?LIME:ALERT,14);
                v.setGravity(Gravity.CENTER);
            }
        }
    }
    private void capture(Journal.Session active,boolean endpoint){
        boolean start=active==null,finish=!start && endpoint,dc=chargeMode.equals("DC");
        if(!start){site=active.setup.site;chargeMode=active.setup.mode;}
        readings.clear();edited.clear();lastPair.clear();summary=null;previewAction=null;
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
        warnings.clear();
        LinearLayout p=card(main,(start?getString(R.string.s_start_stamp):finish?getString(R.string.s_end_stamp):getString(R.string.s_reading))+" · "+kind(chargeMode,site));
        LinearLayout note=row(p);
        captureNote=text(part(note,1),model()==0||fromNotes?getString(R.string.s_enter_manually):snapshot.isEmpty()?getString(R.string.s_no_fresh_adb_data_enter_readings):getString(R.string.s_adb_readings_captured_check_values),BLUE,14);
        if(start)button(note,getString(R.string.cx_switch),()->switchType());
        timeFields(p,start,history);
        LinearLayout meter=wide()?firstLine:row(p);
        if(start&&site==1)box(meter,"before",getString(R.string.s_external_meter_reading_kwh),"");
        if(finish){
            if(site==2)box(meter,"station",getString(R.string.cx_receipt)+getString(R.string.s_kwh),"");
            else if(isFinite(active.setup.meterStart)){
                box(meter,"after",getString(R.string.s_final_meter_kwh),"");
                text(p,getString(R.string.s_starting_reading)+group(active.setup.meterStart),BLUE,13);
            }else if(site==0)box(meter,"after",getString(R.string.s_meter_difference_for_session_kwh),"");
            else text(p,getString(R.string.cx_partial)+" · "+getString(R.string.s_initial_meter_kwh),ALERT,14);
        }
        LinearLayout second=row(p);
        box(second,"soc",finish?getString(R.string.s_final_soc_alt):"SOC, %","");
        box(second,"soh","SOH, %",active!=null&&isFinite(active.first().soh)?decimal(active.first().soh):draft.getString("soh",""));
        if(!wide())second=row(p);
        if(start&&!dc&&site==1){
            box(second,"phases",getString(R.string.cx_phases),draft.getString("log.phases",draft.getString("phases","1")));
            text(p,getString(R.string.cx_actual),WHITE,16);
            LinearLayout line=row(p);
            box(line,"volts",getString(R.string.s_actual_voltage_v),draft.getString("log.volts",draft.getString("volts","230")));
            box(line,"amps",getString(R.string.s_actual_charging_current_a),draft.getString("log.amps",""));
            box(wide()?line:row(p),"power",getString(R.string.cx_power),"");
            normalize("phases");
        }
        if(finish&&site==2)box(second,"paid",getString(R.string.s_paid)+" · "+(active.tariff.currency.isEmpty()?currency():active.tariff.currency),"");
        if(finish&&site!=2){
            
            box(second,"station",getString(R.string.cx_station)+getString(R.string.s_kwh),"");
            helpLabel(p,getString(R.string.cx_optional),getString(R.string.cx_station)+" · "+stage(2)+" → "+stage(1)+"\n"+getString(R.string.s_from_grid)+" → "+getString(R.string.cx_station)+" → "+getString(R.string.cx_car));
        }
        if(start&&site==2)text(p,getString(R.string.s_end_stamp)+" · "+getString(R.string.cx_receipt)+getString(R.string.s_kwh)+" / "+getString(R.string.s_paid),BLUE,14);
        if(endpoint)billing(side,active,history);
        if(finish){summary=column();p.addView(summary);}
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
        field(q,"odo",getString(R.string.s_odometer_km),"");
        field(q,"outside","t° "+getString(R.string.s_outside_c),"");
        field(q,"min","t° "+getString(R.string.s_battery_min_c),"");
        field(q,"max","t° "+getString(R.string.s_battery_max_c),"");
        if(finish){
            previewAction=()->preview(active);
            for(EditText e:readings.values())onText(e,this::later);
            for(EditText e:new EditText[]{recordDate,recordClock,rateInput})onText(e,this::later);
            preview(active);
        }
        top();
    }
    private void record(Journal.Session active,boolean finish){
        if(!validateInputs())return;
        boolean start=active==null;
        try{
            if(!Double.isFinite(value("soc"))) throw new IllegalArgumentException(getString(R.string.s_enter_soc));
            long stamp = manualTime ? enteredTime() : captured;
            if (stamp < 0 || stamp > System.currentTimeMillis()) { message(getString(R.string.s_future)); return; }
            if (active != null && stamp <= active.last().time) { message(getString(R.string.s_order)); return; }
            Journal.Sample sample=new Journal.Sample(stamp,value("soc"),value("soh"),value("min"),value("mean"),value("max"),
                value("outside"),value("odo"),origin(),value("total"),value("session"),value("remaining"),
                snapshot.containsKey("session") && !edited.contains("session"));
            Exchange.ranges(sample);
            Journal.Session result;
            SharedPreferences.Editor prefs=draft.edit();
            if(start){
                boolean dc=chargeMode.equals("DC");
                double phases=dc?0:value("phases");
                if(!dc && site==2)phases=1; // encoded mode only, Setup drops unknown public phases
                if(!dc && phases!=1 && phases!=3) throw new IllegalArgumentException(getString(R.string.s_use_1_or_3_phases));
                if(value("before")<0) throw new IllegalArgumentException(getString(R.string.s_meter_cannot_be_negative));
                Journal.Setup setup=new Journal.Setup(dc?"DC":"AC",nominal(),(int)phases,value("volts"),value("amps"),value("before"),site);
                Exchange.electrical(setup);
                Tariff t=tariff();
                result=journal.start(setup,sample,t);
                rememberTariff(prefs,t);
                if(manualRate) prefs.putLong("manualRateStart",stamp);
                else prefs.remove("manualRateStart");
                if (manualTime) prefs.putLong("manualStart",stamp);
                else prefs.remove("manualStart");
                prefs.putString("nominal",decimal(setup.nominal));
                if(!dc && site==1) prefs.putString("log.phases",decimal(phases));
                for(String key:new String[]{"amps","volts"}) if(Double.isFinite(value(key))) prefs.putString((dc?"dc.":"log.")+key,decimal(value(key)));
            }else if(finish){
                Session finishData=finished(active,sample);
                Tariff t=finishData.tariff;
                result=journal.finishSplit(sample,finishData.meterKwh,t,finishData.station);
                rememberTariff(prefs,t);
            }else result=journal.add(sample);
            if(finish) prefs.remove("manualStart").remove("manualRateStart");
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

    private boolean inDetail;
    private int typeFilter,quality,stageFilter,sort,offset;
    private boolean reverse=true;
    private LocalDate since,until;
    private void resetFilters(){typeFilter=quality=stageFilter=sort=offset=0;since=until=null;reverse=true;}
    private int type(Session s){return s.setup.site==0?5:(s.setup.mode.equals("DC")?2:0)+(s.setup.site==2?1:2);}
    private LocalDate day(long stamp){return Instant.ofEpochMilli(stamp).atZone(ZoneId.systemDefault()).toLocalDate();}
    private String date(long stamp){return DateTimeFormatter.ofPattern("dd.MM.yy\nHH:mm").withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(stamp));}
    private void selectFilter(LinearLayout r,String[] choices,int ix,java.util.function.IntConsumer change){
        button(r,choices[ix]+" ▾",()->new AlertDialog.Builder(this).setSingleChoiceItems(choices,ix,(d,i)->{
            d.dismiss();change.accept(i);open(page);
        }).show());
    }
    private void period(){
        LocalDate d=since==null?LocalDate.now().withDayOfMonth(1):since;
        DatePickerDialog from=new DatePickerDialog(this,(v,y,m,a)->{
            LocalDate first=LocalDate.of(y,m+1,a),last=until==null||until.isBefore(first)?LocalDate.now():until;
            DatePickerDialog to=new DatePickerDialog(this,(z,b,c,e)->{
                since=first;until=LocalDate.of(b,c+1,e);open(page);
            },last.getYear(),last.getMonthValue()-1,last.getDayOfMonth());
            to.getDatePicker().setMinDate(first.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli());
            to.setTitle(R.string.s_finish_alt);to.show();
        },d.getYear(),d.getMonthValue()-1,d.getDayOfMonth());
        from.getDatePicker().setMaxDate(System.currentTimeMillis());from.setTitle(R.string.s_start);
        from.setButton(DialogInterface.BUTTON_NEUTRAL,getString(R.string.s_all),(v,i)->{since=until=null;open(page);});from.show();
    }
    private double sortKey(Session s){
        switch(sort){
            case 0:return s.first().time;
            case 1:return type(s);
            case 2:return s.last().soc-s.first().soc;
            case 3:return s.billed();
            case 4:return s.cost();
            default:return s.pct(stageFilter,sort==6);
        }
    }
    private void overview(List<Session> entries,boolean analysis){
        LinearLayout bar=strip(body);
        button(bar,(since==null?getString(R.string.cx_period):since+" — "+until)+" ▾",this::period);
        String[] k=types();
        selectFilter(bar,new String[]{getString(R.string.cx_type),k[0],k[1],k[2],k[3],"AC/DC · ?"},typeFilter,i->typeFilter=i);
        selectFilter(bar,new String[]{getString(R.string.s_all),getString(R.string.cx_full),missing()},quality,i->quality=i);
        List<Session> list=new ArrayList<>();
        int count=0;
        for(Session s:entries){
            if(!s.complete()){
                if(!analysis)button(body,"▶ "+getString(R.string.s_session_in_progress)+" · "+time(s.first().time),()->open(1));
                continue;
            }
            LocalDate d=day(s.first().time);
            if(since!=null&&(d.isBefore(since)||d.isAfter(until))||typeFilter!=0&&typeFilter!=type(s))continue;
            count++;
            if(quality==0||quality==1==s.full())list.add(s);
        }
        if(!analysis){
            button(bar,"↑ "+getString(R.string.cx_import),()->csv(null));
            icon(bar,"ⓘ",getString(R.string.cx_import),this::csvHelp);
        }
        button(bar,"↓ CSV",()->csv(list)).setEnabled(!list.isEmpty());
        if(list.isEmpty()){text(body,getString(R.string.s_log_a_session_to_see_its),BLUE,16);return;}
        if(analysis){analysis(list,count);return;}
        LinearLayout lossbar=strip(body);
        text(lossbar,getString(R.string.s_loss_title),WHITE,16);
        for(int j=0;j<3;j++){
            int n=j;
            Button b=button(lossbar,stage(j),()->{stageFilter=n;open(2);});if(j==stageFilter)b.setTextColor(LIME);
        }
        if(stageFilter==2&&sort==6)sort=5;
        list.sort((a,b)->{
            double v=sortKey(a),w=sortKey(b);
            if(isNaN(v)||isNaN(w))return Boolean.compare(isNaN(v),isNaN(w));
            return Double.compare(v,w)*(reverse?-1:1);
        });
        HorizontalScrollView table=new HorizontalScrollView(this);table.setFillViewport(true);
        body.addView(table,MATCH_PARENT,WRAP_CONTENT);
        LinearLayout inside=column();inside.setMinimumWidth(dp(850));table.addView(inside);
        LinearLayout titles=row(inside);titles.setBackgroundColor(FIELD);
        String[] cols={getString(R.string.s_start),getString(R.string.cx_type),"SOC",getString(R.string.s_kwh),getString(R.string.s_cost),
            stageFilter==2?stage(2):getString(R.string.cx_car),"SOC/SOH"};
        float[] weights={1.1f,1.9f,1.25f,1.25f,1.3f,1.35f,1.15f};
        int limit=stageFilter==2?6:7;
        for(int i=0;i<limit;i++){
            int ix=i;
            TextView t=text(part(titles,weights[i]),cols[i]+(i==sort?(reverse?" ↓":" ↑"):""),WHITE,14);t.setMinHeight(dp(46));
            t.setOnClickListener(v->{reverse=sort!=ix||!reverse;sort=ix;open(2);});
        }
        ListView scroll=new ListView(this);
        inside.addView(scroll,MATCH_PARENT,Math.max(dp(206),getResources().getDisplayMetrics().heightPixels-dp(350)));
        scroll.setAdapter(new BaseAdapter(){
            public int getCount(){return list.size();}
            public Session getItem(int i){return list.get(i);}
            public long getItemId(int i){return getItem(i).first().time;}
            public View getView(int index,View recycled,ViewGroup parent){
                LinearLayout line=(LinearLayout)recycled;
                if(line==null){
                    line=new LinearLayout(Dashboard.this);
                    line.setGravity(Gravity.CENTER_VERTICAL);line.setMinimumHeight(dp(60));
                    for(int i=0;i<limit;i++)text(part(line,weights[i]),"",i==5&&limit==7?ALERT:i==6?LIME:i==1?BLUE:WHITE,14);
                }
                line.setBackgroundColor(index%2==0?NAVY:CARD);
                Session s=list.get(index);
                String[] cells={date(s.first().time),kind(s.setup.mode,s.setup.site)+"\n"+duration(s),decimal(s.first().soc)+" → "+decimal(s.last().soc)+" %",
                    (s.tariff.estimatedMeter?"≈ ":"")+kwh(s.billed())+"\n"+stage(s.setup.site==2?1:0),cost(s),pct(s.pct(stageFilter,false)),pct(s.pct(stageFilter,true))};
                for(int i=0;i<limit;i++)((TextView)((LinearLayout)line.getChildAt(i)).getChildAt(0)).setText(cells[i]);
                return line;
            }
        });
        scroll.setOnItemClickListener((parent,v,pos,id)->{offset=scroll.getFirstVisiblePosition();detail(list.get(pos));});
        scroll.setSelection(Math.min(offset,list.size()-1));offset=0;
        Map<String,java.math.BigDecimal> sums=new LinkedHashMap<>();
        for(Session s:list)if(isFinite(s.cost()))sums.merge(s.tariff.currency,java.math.BigDecimal.valueOf(s.cost()),java.math.BigDecimal::add);
        StringBuilder footer=new StringBuilder("Σ "+list.size());
        sums.forEach((unit,n)->footer.append("   ·   ").append(n.toPlainString()).append(" ").append(unit));
        text(body,footer+"     —  "+missing(),WHITE,15);
    }
    private void analysis(List<Session> list,int count){
        LinearLayout c=card(body,getString(R.string.cx_balance)+"   "+list.size()+" / "+count);
        String[] names={getString(R.string.s_from_grid),getString(R.string.cx_station),getString(R.string.cx_car),"SOC/SOH"};
        LinearLayout h=row(c);
        for(int j=0;j<4;j++){
            double sum=0;int n=0;
            for(Session s:list){
                double v=j==0?s.meterKwh:j==1?s.station:j==2?s.readingsKwh():s.socKwh();
                if(isFinite(v)){sum+=v;n++;}
            }
            text(part(h,1),names[j]+" ("+n+")\n"+(n==0?"—":kwh(sum)),j==2?ALERT:j==3?LIME:WHITE,15);
        }
        for(int stage:new int[]{2,1,0}){
            LinearLayout r=row(c);
            text(part(r,1),stage(stage),WHITE,16);
            for(boolean soc:new boolean[]{false,true}){
                if(stage==2&&soc)break;
                double sum=0,input=0;int n=0;
                for(Session s:list)if(isFinite(s.loss(stage,soc))){
                    input+=s.input(stage);sum+=s.loss(stage,soc);n++;
                }
                LinearLayout box=part(r,stage==2?2:1);
                final String calculation=kwh(sum)+" / "+kwh(input)+" × 100 = "+pct(sum/input*100);
                final String name=stage(stage);
                TextView metric=text(box,(n==0?"—":kwh(sum)+" · "+pct(sum/input*100))+"  ("+n+") ⓘ",stage==2?WHITE:soc?LIME:ALERT,15);
                metric.setOnClickListener(v->info(name,calculation));
                ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
                bar.setMax(1000);bar.setProgress((int)Math.round(sum/input*1000));box.addView(bar,MATCH_PARENT,dp(8));
            }
        }
        button(c,getString(R.string.s_history)+" ›",()->open(2));
        body.addView(Charts.insights(this,list));
    }
    private void fold(String name,View contents){
        contents.setVisibility(View.GONE);
        Button b=button(body,name+" ▾",()->contents.setVisibility(contents.getVisibility()==View.GONE?View.VISIBLE:View.GONE));
        b.getLayoutParams().width=MATCH_PARENT;body.addView(contents);
    }
    private void detail(Session s){
        body.removeAllViews();inDetail=true;
        LinearLayout actions=strip(body);
        button(actions,getString(R.string.s_history_alt),()->open(2));
        text(actions,kind(s.setup.mode,s.setup.site)+" · "+time(s.first().time)+" → "+time(s.last().time),WHITE,15);
        button(actions,"✎ "+getString(R.string.cx_edit),()->new Revision(s).show(0));
        button(actions,"↓ CSV",()->csv(Collections.singletonList(s)));
        LinearLayout line=wide()?row(body):body;
        LinearLayout main=wide()?part(line,1.4f):line;
        LinearLayout data=wide()?part(line,1):line;
        totals(card(main,""),s);
        LinearLayout p=card(data,getString(R.string.s_readings));
        if(s.setup.site!=2)button(p,(isFinite(s.meterKwh)||isFinite(s.station)?"✎ ":"＋ ")+getString(R.string.s_meter)+group(s.setup.meterStart)+" → "+group(s.meterEnd()),()->new Revision(s).show(0));
        text(p,getString(R.string.cx_station)+"   "+kwh(s.station),WHITE,15);
        text(p,"SOC   "+pct(s.first().soc)+" → "+pct(s.last().soc)+"\nSOH   "+pct(s.first().soh)+" → "+pct(s.last().soh),WHITE,15);
        text(p,getString(R.string.s_current_capacity)+"   "+kwh(s.capacityKwh()),BLUE,15);
        text(p,getString(R.string.s_gain)+" · "+getString(R.string.cx_car)+"   "+kwh(s.readingsKwh()),ALERT,15);
        text(p,getString(R.string.s_gain)+" · SOC/SOH   "+kwh(s.socKwh()),LIME,15);
        if(isFinite(s.setup.volts))text(p,number(s.setup.volts)+" V · "+number(s.setup.amps)+" A · "+s.setup.phases+" ×",WHITE,15);
        text(p,getString(R.string.s_current_rate)+"   "+number(s.tariff.rate)+" "+s.tariff.currency+"/"+getString(R.string.s_kwh),WHITE,15);
        fold(getString(R.string.cx_chart),Charts.session(this,s));
        LinearLayout samples=column();
        for(Sample q:s.points){
            text(samples,time(q.time)+" · "+pct(q.soc)+" · "+kwh(q.remaining)+" · "+q.source,BLUE,15);
            text(samples,number(q.min)+" / "+number(q.mean)+" / "+number(q.max)+getString(R.string.s_c_min_mean_max_noutside)+number(q.outside)+" °C · "+group(q.odo)+" km",MUTED,14);
        }
        fold(getString(R.string.cx_points),samples);top();
    }
    @Override public void onBackPressed(){
        if(inDetail)open(2);
        else if(snapshot!=null)open(1);
        else super.onBackPressed();
    }
    private final class Revision {
        final Session old;
        final Map<String,String> fields=new LinkedHashMap<>(),initial=new LinkedHashMap<>();
        final List<Sample> points=new ArrayList<>();
        final List<String> pair=new ArrayList<>();
        int routeIndex,selected,tariffIndex,tab;
        LinearLayout form,tabsPanel,changes;
        AlertDialog dialog;
        boolean changed;
        final String[] sampleKeys={"soc","soh","min","mean","max","outside","odo","total","session","remaining"};
        final String[] labels={"SOC, %","SOH, %",getString(R.string.s_battery_min_c),"t° Ø, °C",getString(R.string.s_battery_max_c),getString(R.string.s_outside_c),getString(R.string.s_odometer_km),getString(R.string.s_total_consumption_kwh),"Δ kWh",getString(R.string.s_energy_in_battery_kwh)};
        Revision(Session target){old=target;load(old);initial.putAll(fields);}
        void load(Session s){
            points.clear();fields.clear();pair.clear();
            routeIndex=type(s)-1;tariffIndex=s.tariff.type.ordinal();
            for(Sample point:s.points)add(point);
            Setup x=s.setup;
            String[] names={"before","after","station","nominal","phases","volts","amps","power","rate","paid","grid"};
            double[] vals={x.meterStart,s.meterEnd(),s.station,x.nominal,x.phases,x.volts,x.amps,
                x.volts*x.amps*Math.max(1,x.phases),s.tariff.rate,s.tariff.paid,s.meterKwh};
            for(int i=0;i<names.length;i++)fields.put(names[i],names[i].equals("power")?group(vals[i]):decimal(vals[i]));
            fields.put("unit",s.tariff.currency.isEmpty()?currency():s.tariff.currency);
            selected=0;
        }
        void add(Sample point){
            String id=points.size()+".";
            points.add(point);
            ZonedDateTime z=Instant.ofEpochMilli(point.time).atZone(ZoneId.systemDefault());
            fields.put(id+"date",z.format(RecordTime.DATE));fields.put(id+"clock",z.format(RecordTime.TIME));
            double[] a=Exchange.values(point);
            for(int i=0;i<a.length;i++)fields.put(id+sampleKeys[i],i==6?group(a[i]):decimal(a[i]));
        }
        boolean dirty(String key){return !Objects.equals(fields.get(key),initial.get(key));}
        double n(String k){return Exchange.number(fields.get(k));}
        Sample readPoint(int index){
            String id=index+".";
            Sample p=points.get(index);
            double[] a=new double[10];boolean modified=false;
            for(int i=0;i<a.length;i++){a[i]=n(id+sampleKeys[i]);modified|=dirty(id+sampleKeys[i]);}
            long t=dirty(id+"clock")||dirty(id+"date")?
                RecordTime.parse(fields.get(id+"date"),fields.get(id+"clock"),ZoneId.systemDefault()):p.time;
            Sample v=Exchange.sample(t,a,modified&&p.source!=Source.MANUAL?Source.MIXED:p.source,p.adbCounter&&!dirty(id+"session"));
            Exchange.ranges(v);return v;
        }
        Session read(){
            List<Sample> ps=new ArrayList<>();
            for(int i=0;i<points.size();i++)ps.add(readPoint(i));
            for(int i=1;i<ps.size();i++)if(ps.get(i).time<=ps.get(i-1).time||ps.get(i).time>System.currentTimeMillis())throw new IllegalArgumentException();
            int place=routeIndex==4?0:routeIndex%2==0?2:1;
            String mode=routeIndex==4?old.setup.mode:routeIndex<2?"AC":"DC";
            double ph=mode.equals("DC")?0:place==2?1:n("phases");
            if(mode.equals("AC")&&ph!=1&&ph!=3)throw new IllegalArgumentException();
            boolean supply=mode.equals("AC")&&place!=2;
            Setup setup=new Setup(mode,n("nominal"),(int)ph,supply?n("volts"):place==0?n("volts"):NaN,
                supply?n("amps"):place==0?n("amps"):NaN,place==2?NaN:n("before"),place);
            Exchange.electrical(setup);
            double grid=place==2?NaN:isFinite(setup.meterStart)?Journal.difference(setup.meterStart,n("after")):place==0?n("grid"):NaN;
            if(place==1&&!isFinite(setup.meterStart)&&!dirty("before")&&!dirty("after")&&old.setup.site==1)grid=n("grid");
            if(grid<=0)throw new IllegalArgumentException("grid");
            if(place!=2&&isFinite(n("after"))&&!isFinite(setup.meterStart))throw new IllegalArgumentException();
            double station=n("station");
            Tariff.Type tt=Tariff.Type.values()[tariffIndex];
            if(tt==Tariff.Type.NONE&&isFinite(n("rate")))tt=Tariff.Type.OWN;
            Tariff t=new Tariff(tt,n("rate"),n("paid"),false,fields.get("unit"));
            if(old.tariff.estimatedMeter&&old.setup.site==2&&!dirty("station"))station=NaN;
            if(place==2&&!isFinite(station)&&t.rate>0&&t.paid>0){
                station=t.inferredKwh();t=t.withEstimate(true);
            }
            if(place==0&&old.tariff.estimatedMeter&&!dirty("grid")&&!dirty("after")){
                grid=t.inferredKwh();t=t.withEstimate(isFinite(grid));
            }
            return new Session(null,setup,ps,true,grid,t,station);
        }
        void input(LinearLayout parent,String key,String label){
            if(!label.isEmpty())text(parent,label,MUTED,14);
            EditText e=new EditText(Dashboard.this);e.setTextColor(WHITE);e.setTextSize(16);e.setSingleLine();e.setSelectAllOnFocus(true);e.setMinHeight(dp(46));
            e.setContentDescription(label.isEmpty()?key:label);e.setSaveEnabled(false);
            if(!key.equals("unit"))e.setKeyListener(android.text.method.DigitsKeyListener.getInstance("0123456789.,:+- \u202f"));
            e.setText(fields.get(key));tint(e,!dirty(key)&&e.length()>0,false);
            parent.addView(e,MATCH_PARENT,WRAP_CONTENT);
            onText(e,()->{
                if(program)return;fields.put(key,e.getText().toString());changed=true;tint(e,false,false);
                if(Arrays.asList("power","amps","volts").contains(key)){
                    pair.remove(key);pair.add(key);if(pair.size()>2)pair.remove(0);
                }
                try{if(!key.equals("unit")&&!key.endsWith(".date")&&!key.endsWith(".clock"))n(key);}
                catch(Exception ex){tint(e,false,true);}
                refresh();
            });
            if(Arrays.asList("power","amps","volts","phases").contains(key))e.setOnFocusChangeListener((v,focus)->{
                if(!focus&&dirty(key)){
                    try{derive();for(Map.Entry<String,EditText> cell:electrical.entrySet()){
                        EditText field=cell.getValue();String k=cell.getKey(),value=fields.get(k);
                        if(!value.contentEquals(field.getText())){program=true;try{field.setText(value);tint(field,!pair.contains(k),false);}finally{program=false;}}
                    }refresh();}catch(Exception ex){tint(e,false,true);error();}
                }
            });
            electrical.put(key,e);
        }
        final Map<String,EditText> electrical=new HashMap<>();
        boolean program;
        void derive(){
            if(pair.isEmpty()&&!dirty("phases"))return;
            if(pair.contains("power"))fields.put("power",group(Exchange.power(n("power"))));
            double u=n("volts"),i=n("amps"),p=n("power"),ph=n("phases");
            String k=dependent(pair,u,i,p);
            if(k!=null){
                double v=calc(k,ph,u,i,p);
                if(!isFinite(v))throw new IllegalArgumentException();
                fields.put(k,k.equals("power")?group(v):decimal(v));
            }
        }
        void error(){changes.removeAllViews();text(changes,getString(R.string.cx_invalid),ALERT,16);dialog.getButton(-1).setEnabled(false);}
        void refresh(){
            changes.removeAllViews();
            try{
                Session s=read();
                text(changes,getString(R.string.cx_compare),BLUE,17);
                text(changes,getString(R.string.s_duration)+"  "+duration(old)+" → "+duration(s),WHITE,15);
                text(changes,getString(R.string.s_from_grid)+kwh(old.meterKwh)+" → "+kwh(s.meterKwh),WHITE,15);
                text(changes,getString(R.string.cx_station)+"  "+kwh(old.station)+" → "+kwh(s.station),WHITE,15);
                text(changes,getString(R.string.s_cost)+"  "+cost(old)+" → "+cost(s),WHITE,15);
                for(int stage:new int[]{2,1,0}){
                    if(!isFinite(s.input(stage))&&!isFinite(old.input(stage)))continue;
                    text(changes,stage(stage),BLUE,14);
                    for(boolean soc:new boolean[]{false,true}){
                        if(stage==2&&soc)break;
                        text(changes,(stage==2?"":soc?"SOC/SOH  ":getString(R.string.cx_car)+"  ")+pct(old.pct(stage,soc))+" → "+pct(s.pct(stage,soc)),stage==2?WHITE:soc?LIME:ALERT,14);
                    }
                }
                double peak=s.points.stream().mapToDouble(a->a.max).filter(Double::isFinite).max().orElse(NaN);
                text(changes,getString(R.string.s_battery_max_c)+"  "+number(peak),WHITE,14);
                dialog.getButton(-1).setEnabled(changed);
            }catch(Exception e){error();}
            for(String key:fields.keySet())if(dirty(key)&&initial.containsKey(key)){
                button(changes,"↶ "+key+"   "+initial.get(key)+" → "+fields.get(key),()->{
                    fields.put(key,initial.get(key));pair.clear();if(Arrays.asList("power","amps","volts").contains(key))
                        for(String t:new String[]{"power","amps","volts"})fields.put(t,initial.get(t));
                    render();
                });
            }
        }
        void both(String key,String title){
            LinearLayout r=row(form);
            text(part(r,1.3f),title,WHITE,14);
            input(part(r,1),"0."+key,"");input(part(r,1),(points.size()-1)+"."+key,"");
        }
        void render(){
            electrical.clear();form.removeAllViews();tabsPanel.removeAllViews();
            int[] titles={R.string.s_readings,R.string.cx_network,R.string.cx_pay,R.string.cx_points};
            for(int i=0;i<4;i++){int n=i;Button b=button(tabsPanel,getString(titles[i]),()->{tab=n;render();});if(tab==i)b.setTextColor(LIME);}
            if(tab==0){
                LinearLayout h=row(form);part(h,1.3f);text(part(h,1),getString(R.string.s_start),BLUE,13);text(part(h,1),getString(R.string.s_finish_alt),BLUE,13);
                both("date",getString(R.string.s_date));both("clock",getString(R.string.s_time));
                if(routeIndex%2==1||routeIndex==4){
                    LinearLayout r=row(form);text(part(r,1.3f),getString(R.string.s_meter),WHITE,14);
                    input(part(r,1),"before","");input(part(r,1),"after","");
                    if(!isFinite(old.setup.meterStart)&&(routeIndex==4||isFinite(old.meterKwh)))input(form,"grid",getString(R.string.s_meter_energy_kwh));
                }
                both("soc","SOC, %");both("soh","SOH, %");both("remaining",labels[9]);
                input(form,"station",getString(R.string.cx_station)+getString(R.string.s_kwh));
            }else if(tab==1){
                String[] options=types();
                button(form,(routeIndex==4?old.setup.mode:options[routeIndex])+" ▾",()->new AlertDialog.Builder(Dashboard.this)
                    .setItems(options,(d,i)->{routeIndex=i;changed=true;pair.clear();if(i<2&&"0".equals(fields.get("phases")))fields.put("phases","1");render();}).show());
                input(form,"nominal",getString(R.string.s_nominal_capacity_kwh));
                if(routeIndex==1||routeIndex==4){
                    if(routeIndex!=4||old.setup.phases!=0)input(form,"phases",getString(R.string.cx_phases));
                    input(form,"volts",getString(R.string.s_actual_voltage_v));
                    input(form,"amps",getString(R.string.s_actual_charging_current_a));
                    input(form,"power",getString(R.string.cx_power));
                }
            }else if(tab==2){
                String[] rates=new String[4];for(int j=0;j<4;j++)rates[j]=getString(TARIFF_LABELS[j]);
                button(form,rates[tariffIndex]+" ▾",()->new AlertDialog.Builder(Dashboard.this).setItems(rates,(d,i)->{
                    tariffIndex=i;fields.put("rate",i==0?"":draft.getString(rateKey(fields.get("unit"),Tariff.Type.values()[i]),""));changed=true;render();
                }).show());
                input(form,"unit",getString(R.string.s_currency));input(form,"rate",getString(R.string.s_rate));input(form,"paid",getString(R.string.s_paid));
            }else{
                String[] names=new String[points.size()];
                for(int i=0;i<names.length;i++)names[i]=fields.get(i+".date")+" "+fields.get(i+".clock")+" · "+points.get(i).source;
                LinearLayout actions=strip(form);
                button(actions,names[selected]+" ▾",()->new AlertDialog.Builder(Dashboard.this).setItems(names,(d,i)->{selected=i;render();}).show());
                button(actions,"＋ "+getString(R.string.s_add_reading),this::insert);
                String id=selected+".";
                LinearLayout h=row(form);input(part(h,1),id+"date",getString(R.string.s_date));input(part(h,1),id+"clock",getString(R.string.s_time));
                for(int i=0;i<10;i+=2){LinearLayout r=row(form);for(int j=i;j<i+2;j++)input(part(r,1),id+sampleKeys[j],labels[j]);}
            }
            refresh();
        }
        void insert(){
            try{
                int i=Math.min(selected,points.size()-2);
                Sample a=readPoint(i),b=readPoint(i+1);
                if(b.time-a.time<120000)throw new IllegalArgumentException();
                int n=points.size();
                add(new Sample(a.time+(b.time-a.time)/2,a.soc,a.soh,NaN,NaN,NaN,NaN,NaN));
                selected=i+1;points.add(selected,points.remove(n));
                for(Map<String,String> map:Arrays.asList(fields,initial)){
                    Map<String,String> next=new LinkedHashMap<>();
                    for(Map.Entry<String,String> item:map.entrySet()){
                        String key=item.getKey();int dot=key.indexOf('.');
                        if(dot>0){int index=Integer.parseInt(key.substring(0,dot));key=(index==n?selected:index>=selected?index+1:index)+key.substring(dot);}
                        next.put(key,item.getValue());
                    }
                    map.clear();map.putAll(next);
                }
                fields.put(selected+".soc","");changed=true;render();
            }catch(Exception e){message(getString(R.string.s_order));}
        }
        void show(int start){
            tab=start;ScrollView scroll=new ScrollView(Dashboard.this);LinearLayout root=column();scroll.addView(root);
            root.setPadding(dp(8),dp(4),dp(8),dp(4));root.setBackgroundColor(NAVY);
            LinearLayout panes=wide()?row(root):root;
            LinearLayout left=wide()?part(panes,1.3f):panes;
            tabsPanel=strip(left);form=card(left,"");
            LinearLayout right=wide()?part(panes,1):panes;changes=card(right,"");
            button(right,"↶ "+getString(R.string.cx_undo),()->{load(old.original==null?old:old.original);changed=old.original!=null;render();});
            dialog=new AlertDialog.Builder(Dashboard.this).setView(scroll).setPositiveButton(R.string.s_save,null).setNegativeButton(R.string.s_cancel,null).setCancelable(false).show();
            dialog.getWindow().setLayout(MATCH_PARENT,MATCH_PARENT);
            dialog.getButton(-2).setOnClickListener(v->{if(!changed)dialog.dismiss();else new AlertDialog.Builder(Dashboard.this).setMessage(R.string.cx_discard).setPositiveButton(android.R.string.ok,(d,i)->dialog.dismiss()).setNegativeButton(android.R.string.cancel,null).show();});
            dialog.getButton(-1).setOnClickListener(v->{
                try{derive();Session s=read();Session saved=journal.commit(old,Collections.singletonList(s));dialog.dismiss();detail(saved);}
                catch(IllegalArgumentException e){message(validation(e));}
                catch(IOException e){message(getString(R.string.s_journal_write_failed));}
                catch(RuntimeException e){message(getString(R.string.cx_invalid));}
            });
            render();
        }
    }
    private List<Session> exporting;
    private Journal importer;
    String pendingUpdate;
    private void csvHelp(){
        info(getString(R.string.cx_import),getString(R.string.cx_help)+"\n\n"+Exchange.HELP+"\n\n"+
            "meter_start / meter_end · "+getString(R.string.s_external_meter_reading_kwh)+"\nstation_kwh · "+getString(R.string.cx_station)+"\nbattery_start / battery_end · "+getString(R.string.s_energy_in_battery_kwh)+"\nrate · "+getString(R.string.s_rate)+"\npaid · "+getString(R.string.s_paid));
    }
    private void csv(List<Session> data){
        exporting=data;importer=journal;
        Intent i=data==null?new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*"):
            new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("text/csv").putExtra(Intent.EXTRA_TITLE,"ChargeXplorer-"+LocalDate.now()+".csv");
        try{startActivityForResult(i.addCategory(Intent.CATEGORY_OPENABLE),data==null?18:EXPORT);}
        catch(ActivityNotFoundException e){message(getString(R.string.s_no_document_picker_available));}
    }
    @Override protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(code==19){String tag=pendingUpdate;pendingUpdate=null;if(tag!=null&&getPackageManager().canRequestPackageInstalls())Updates.install(this,tag);return;}
        if(code==REPORT){saveReport(result,data);return;}
        if(result!=RESULT_OK||data==null||data.getData()==null)return;
        final Journal book=importer;
        List<Session> sessions=exporting;
        if(book==null||book!=journal){message(getString(R.string.s_export_unavailable_reopen_the_session_and));return;}
        Uri uri=data.getData();
        if(!"content".equals(uri.getScheme()))return;
        new Thread(()->{
            try{
                if(code==EXPORT){
                    try(Writer out=new BufferedWriter(new OutputStreamWriter(getContentResolver().openOutputStream(uri,"wt"),StandardCharsets.UTF_8))){
                        Exchange.export(sessions,out);
                    }
                    runOnUiThread(()->message(getString(R.string.s_csv_saved)));
                }else if(code==18){
                    Exchange x=new Exchange();
                    ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                    try(InputStream input=getContentResolver().openInputStream(uri)){
                        byte[] buf=new byte[8192];int n;
                        while((n=input.read(buf))!=-1){if(bytes.size()+n>8388608)throw new IOException("CSV > 8 MiB");bytes.write(buf,0,n);}
                    }
                    x.load(new StringReader(bytes.toString("UTF-8")),book.history());
                    runOnUiThread(()->{
                        if(isFinishing()||isDestroyed()||book!=journal)return;
                        String desc=name(vehicle)+"\n"+getString(R.string.cx_import)+" · "+x.rows.size()+"\n"+getString(R.string.cx_skip)+" · "+x.duplicates;
                        if(x.rows.isEmpty()){info("CSV",desc);return;}
                        Session first=x.rows.get(0);
                        new AlertDialog.Builder(this).setTitle(R.string.cx_import).setMessage(desc+"\n"+time(first.first().time)+" → "+time(first.last().time))
                            .setNegativeButton(R.string.s_cancel,null).setPositiveButton(R.string.cx_import,(d,i)->new Thread(()->{
                                try{book.commit(null,x.rows);runOnUiThread(()->{if(book==journal){resetFilters();open(2);}});}
                                catch(Exception e){runOnUiThread(()->message(getString(R.string.s_journal_write_failed)));}
                            }).start()).show();
                    });
                }
            }catch(Exception e){runOnUiThread(()->message(code==18?"CSV · "+e.getMessage():getString(R.string.s_unable_to_save_csv)));}
        },"CX-CSV").start();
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
        LinearLayout stack=column();
        settings.addView(stack,MATCH_PARENT,WRAP_CONTENT);
        LinearLayout adb=card(stack,getString(R.string.s_adb_connection));
        button(adb,getString(R.string.s_configure_adb)+modelLabel(),this::settings);
        LinearLayout report=card(stack,getString(R.string.s_diagnostics));
        if(wide()) {
            p.setLayoutParams(new LinearLayout.LayoutParams(0,WRAP_CONTENT,1));
            LinearLayout.LayoutParams right=new LinearLayout.LayoutParams(0,WRAP_CONTENT,1);
            right.leftMargin=dp(8);
            stack.setLayoutParams(right);
        }
        reportButton=button(report,getString(R.string.s_export_diagnostics_for_all_tabs),this::exportReport);
        modeButton=compareButton=null;
        if(model()!=0){
            modeButton=button(adb,getString(R.string.s_connection)+(modern()?getString(R.string.s_alternative):getString(R.string.s_standard)),()->{
                new AlertDialog.Builder(this).setTitle(getString(R.string.s_adb_connection))
                    .setSingleChoiceItems(new String[]{getString(R.string.s_standard_5037_or_5555),
                        getString(R.string.s_alternative_5555_256_kib)},modern()?1:0,(d,i)->{
                            d.dismiss();draft.edit().putBoolean("adbModern",i==1).apply();reconnect();open(4);
                        }).show();
            });
            compareButton=button(adb,getString(R.string.s_test_both_adb_modes_and_create),this::compare);
            text(adb,getString(R.string.s_only_while_parked_uses_existing_access),MUTED,14);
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
    }
    private void systemInfo(){
        LinearLayout p=card(body,getString(R.string.cx_system));
        button(p,"↻  "+getString(R.string.cx_update),()->Updates.check(this));
        button(p,"CSV  ⓘ",this::csvHelp);
        text(p,deviceInfo(),MUTED,14);
        p=card(body,"");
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
        boolean setup=profiles.getBoolean("setupPending",false);
        new AlertDialog.Builder(this).setTitle(getString(R.string.s_adb_profile)+name(vehicle))
            .setOnCancelListener(d->{if(setup) finish();})
            .setSingleChoiceItems(new String[]{getString(R.string.s_manual),MODELS[1],MODELS[2]},model(),(d,i)->{
                d.dismiss();
                if(setup) profiles.edit().remove("setupPending").apply();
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
        String unit=getString(R.string.s_kwh);
        return number(a)+(Double.isFinite(a)?unit:"")+" → "+number(b)+(Double.isFinite(b)?unit:"")+
                (b>=a?" (+"+number(b-a)+unit+")":b<a?getString(R.string.s_reset):"");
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
                        if(edited.contains(key) || snapshot.containsKey(key)) return;
                        snapshot.put(key,v);
                        if(readings.containsKey(key)){readings.get(key).setText(v);tint(readings.get(key),true,false);}
                    });
                    later();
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
                        "ADB "+link.route()+" · "+android.text.format.DateFormat.format("HH:mm",System.currentTimeMillis())+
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

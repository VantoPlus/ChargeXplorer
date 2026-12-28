// Copyright (c) 2026 VantoPlus
// SPDX-License-Identifier: MIT
package io.github.vantoplus.chargexplorer;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.io.Writer;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.zip.CRC32;

/**
 * One private journal per vehicle. Every change appends one checksummed event.
 * Unknown numeric readings use NaN in memory and empty cells in exported CSV.
 * Reads and writes are serialized within the application's single process.
 */
final class Journal {
    enum Source { MANUAL, VEHICLE, MIXED }

    static final class Setup {
        final String mode;
        final double nominal, volts, amps, meterStart;
        final int phases;

        Setup(String mode, double nominal, int phases, double volts, double amps) {
            this(mode,nominal,phases,volts,amps,Double.NaN);
        }
        Setup(String mode,double nominal,int phases,double volts,double amps,double meterStart) {
            check(Double.isNaN(meterStart) || (Double.isFinite(meterStart) && meterStart>=0),"Check meter start.");
            this.meterStart=meterStart;
            check(("AC".equals(mode) && (phases == 1 || phases == 3))
                    || ("DC".equals(mode) && phases == 0), "Check mode and phase count.");
            positiveOrMissing(nominal, "Nominal capacity must be positive.");
            positiveOrMissing(volts, "Voltage must be positive.");
            positiveOrMissing(amps, "Supply current must be positive.");
            this.mode = mode;
            this.nominal = nominal;
            this.phases = phases;
            this.volts = volts;
            this.amps = amps;
        }
    }

    static final class Sample {
        final long time;
        final double soc, soh, min, mean, max, outside, odo, total, session;
        final Source source;
        final double remaining;
        final boolean adbCounter;

        Sample(long time, double soc, double soh, double min, double mean,
               double max, double outside, double odo) {
            this(time, soc, soh, min, mean, max, outside, odo, Source.MANUAL);
        }

        Sample(long time, double soc, double soh, double min, double mean,
               double max, double outside, double odo, Source source) {
            this(time,soc,soh,min,mean,max,outside,odo,source,Double.NaN,Double.NaN);
        }

        Sample(long time,double soc,double soh,double min,double mean,double max,
               double outside,double odo,Source source,double total,double session) {
            this(time,soc,soh,min,mean,max,outside,odo,source,total,session,Double.NaN,false);
        }

        Sample(long time,double soc,double soh,double min,double mean,double max,
               double outside,double odo,Source source,double total,double session,
               double remaining,boolean adbCounter) {
            this.remaining=remaining;
            this.adbCounter=adbCounter;
            for(double kwh:new double[]{total,session,remaining})
                check(Double.isNaN(kwh) || (Double.isFinite(kwh) && kwh>=0),"Check energy counters.");
            this.total=total;
            this.session=session;
            check(time >= 0 && source != null, "Missing sample time or source.");
            check(soc >= 0 && soc <= 100, "SOC must be between 0 and 100.");
            check(Double.isNaN(soh) || (soh > 0 && soh <= 100), "SOH must be above 0 and at most 100.");
            check(Double.isNaN(odo) || (Double.isFinite(odo) && odo >= 0), "Check odometer.");
            for (double t : new double[] {min, mean, max, outside}) {
                check(Double.isNaN(t) || (t >= -100 && t <= 150), "Check temperatures in Celsius.");
            }
            // Comparisons involving NaN are false, so partial readings are allowed.
            check(!(min > mean || mean > max || min > max), "Check battery temperature order.");
            this.time = time;
            this.soc = soc;
            this.soh = soh;
            this.min = min;
            this.mean = mean;
            this.max = max;
            this.outside = outside;
            this.odo = odo;
            this.source = source;
        }
    }

    /** Immutable snapshot of a completed or ongoing manual session. */
    static final class Session {
        final Setup setup;
        final List<Sample> points;
        final double meterKwh;
        final Tariff tariff;
        private final boolean finished;
        private final File journal;

        private Session(File journal, Setup setup, List<Sample> points, boolean finished, double meterKwh, Tariff tariff) {
            this.tariff = tariff;
            this.journal = journal;
            this.setup = setup;
            this.points = Collections.unmodifiableList(new ArrayList<>(points));
            this.finished = finished;
            this.meterKwh = meterKwh;
        }

        Sample first() { return points.get(0); }
        Sample last() { return points.get(points.size() - 1); }
        boolean complete() { return finished; }

        double meterEnd() {
            return Double.isFinite(meterKwh) && Double.isFinite(setup.meterStart)
                ? java.math.BigDecimal.valueOf(setup.meterStart).add(java.math.BigDecimal.valueOf(meterKwh)).doubleValue() : Double.NaN;
        }
        boolean hasEnergyPair() {
            return finished && Double.isFinite(first().remaining) && Double.isFinite(last().remaining);
        }
        double batteryKwh() {
            if(hasEnergyPair()) return last().remaining>first().remaining ? last().remaining-first().remaining : Double.NaN;
            if (!finished || last().soc <= first().soc) return Double.NaN;
            double health = Double.isNaN(last().soh) ? first().soh : last().soh;
            return setup.nominal * (health / 100) * ((last().soc - first().soc) / 100);
        }

        double lossKwh() {
            double battery = batteryKwh();
            return battery <= meterKwh ? meterKwh - battery : Double.NaN;
        }

        boolean counterReset() {
            double previous=Double.NaN;
            for(Sample point:points) {
                if(!Double.isFinite(point.session)) continue;
                if(point.session<previous) return true;
                previous=point.session;
            }
            return false;
        }

        double counterDelta() {
            double delta=last().session-first().session;
            return finished && delta>0 && !counterReset() ? delta : Double.NaN;
        }

        double counterLoss() {
            double delta=counterDelta();
            return delta<=meterKwh ? meterKwh-delta : Double.NaN;
        }

        double lossPercent() { return lossKwh() / meterKwh * 100; }
    }

    static double difference(double before,double after) {
        if(Double.isNaN(after) || Double.isNaN(before)) return Double.NaN;
        check(after>before && Double.isFinite(after),"Check meter end.");
        return java.math.BigDecimal.valueOf(after).subtract(java.math.BigDecimal.valueOf(before)).doubleValue();
    }

    static double suggestionBefore(List<Session> history, long start) {
        List<Session> earlier = new ArrayList<>();
        for (Session s : history) if (s.complete() && s.last().time <= start
                && s.tariff.type != Tariff.Type.FAST && s.tariff.type != Tariff.Type.SLOW) earlier.add(s);
        return suggestion(earlier);
    }

    // Replay saved starts only. Cancelled forms and unsaved edits do not train the suggestion.
    static double suggestion(List<Session> newestFirst) {
        int zeros=0;
        boolean reset=false;
        double previous=Double.NaN;
        for(int i=newestFirst.size()-1;i>=0;i--) {
            Session s=newestFirst.get(i);
            double start=s.setup.meterStart;
            if(start==0) {
                if(++zeros>=2) reset=true;
            } else {
                zeros=0;
                if(start==previous) reset=false;
            }
            previous=s.meterEnd();
        }
        return reset ? Double.NaN : previous;
    }

    private static final Object LOCK = new Object();
    private static final int START = 1, ADD = 2, FINISH = 3, METER = 4;
    private static final int FORMAT = 6;
    private final File file;
    private final List<Session> completed = new ArrayList<>();
    private final List<Sample> pending = new ArrayList<>();
    private Setup current;
    private Tariff currentTariff = Tariff.NONE;
    private long committed;

    Journal(File directory, String vehicleId) throws IOException {
        check(vehicleId != null && vehicleId.matches("[A-Za-z0-9_-]{1,80}"), "Invalid vehicle ID.");
        if (!directory.isDirectory() && !directory.mkdirs() && !directory.isDirectory()) {
            throw new IOException("Cannot create session directory.");
        }
        file = new File(directory, "sessions-" + vehicleId + ".cxj");
        synchronized (LOCK) { refresh(); }
    }

    Session active() throws IOException {
        synchronized (LOCK) {
            refresh();
            return snapshot();
        }
    }

    private Session snapshot() {
        return current == null ? null : new Session(file, current, pending, false, Double.NaN, currentTariff);
    }

    /** Newest first, including any active session. */
    List<Session> history() throws IOException {
        synchronized (LOCK) {
            refresh();
            List<Session> result = new ArrayList<>(completed);
            if (current != null) result.add(snapshot());
            result.sort((a, b) -> Long.compare(b.first().time, a.first().time));
            return Collections.unmodifiableList(result);
        }
    }

    Session start(Setup setup, Sample point) throws IOException {
        return start(setup, point, Tariff.NONE);
    }

    Session start(Setup setup, Sample point, Tariff tariff) throws IOException {
        return append(START, setup, point, Double.NaN, tariff);
    }

    Session add(Sample point) throws IOException {
        return append(ADD, null, point, Double.NaN, Tariff.NONE);
    }

    /** Meter input is energy delivered over this session in kWh, never a lifetime total. */
    Session finish(Sample point, double meterKwh) throws IOException {
        synchronized (LOCK) {
            refresh();
            return finish(point, meterKwh, currentTariff);
        }
    }

    Session finish(Sample point, double meterKwh, Tariff tariff) throws IOException {
        boolean estimate = Double.isNaN(meterKwh) && tariff.rate > 0 && tariff.paid > 0;
        if (estimate) meterKwh = tariff.inferredKwh();
        return append(FINISH, null, point, meterKwh, tariff.withEstimate(estimate));
    }

    /** Record a late or corrected meter difference without changing the observation timeline. */
    Session setMeter(Session target, double meterKwh) throws IOException {
        synchronized (LOCK) {
            refresh();
            check(target != null && target.complete() && file.equals(target.journal),
                    "Select a completed session for this vehicle.");
            int index = meterIndex(target.first().time, meterKwh);
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream data = new DataOutputStream(bytes);
            data.writeByte(FORMAT);
            data.writeByte(METER);
            data.writeLong(target.first().time);
            data.writeDouble(meterKwh);
            writeFrame(bytes.toByteArray());
            return replaceMeter(index, meterKwh);
        }
    }

    private int meterIndex(long startTime, double energy) {
        check(Double.isFinite(energy) && energy > 0, "Enter a positive meter difference.");
        for (int i = completed.size() - 1; i >= 0; i--) {
            if (completed.get(i).first().time == startTime) return i;
        }
        throw new IllegalArgumentException("Session not found.");
    }

    private Session replaceMeter(int index, double meter) {
        Session previous = completed.get(index);
        Session updated = new Session(file, previous.setup, previous.points, true, meter, previous.tariff.withEstimate(false));
        completed.set(index, updated);
        return updated;
    }

    private void validate(int event, Setup setup, Sample point, double meter) {
        check(point != null, "Enter a sample.");
        if (event == START) {
            check(setup != null && current == null, "Check settings or finish the active session.");
            // Event order is append-only. A handwritten entry may predate a saved charge.
            for (Session s : completed)
                check(point.time < s.first().time || point.time >= s.last().time, "Overlapping charge.");
            return;
        }
        check(current != null, "No active session.");
        Sample previous = pending.get(pending.size() - 1);
        boolean duplicateEnd = event == FINISH && point.time == previous.time
                && point.time > pending.get(0).time && sameReadings(previous, point);
        check(point.time > previous.time || duplicateEnd, "Samples must be in chronological order.");
        for (Session s : completed)
            if (s.first().time > pending.get(0).time)
                check(point.time < s.first().time || (event == FINISH && point.time == s.first().time),
                        "Overlapping charge.");
        positiveOrMissing(meter, "Enter a positive meter difference or leave it blank.");
    }

    private static boolean sameReadings(Sample a, Sample b) {
        return a.adbCounter==b.adbCounter && Double.compare(a.remaining,b.remaining)==0
                && Double.compare(a.total,b.total)==0 && Double.compare(a.session,b.session)==0
                && a.source == b.source && a.soc == b.soc
                && Double.compare(a.soh, b.soh) == 0
                && Double.compare(a.min, b.min) == 0 && Double.compare(a.mean, b.mean) == 0
                && Double.compare(a.max, b.max) == 0 && Double.compare(a.outside, b.outside) == 0
                && Double.compare(a.odo, b.odo) == 0;
    }

    private void apply(int event, Setup setup, Sample point, double meter, Tariff tariff) {
        if (event == START) { current = setup; currentTariff = tariff; }
        if (pending.isEmpty() || pending.get(pending.size() - 1).time != point.time) pending.add(point);
        if (event == FINISH) {
            completed.add(new Session(file, current, pending, true, meter, tariff));
            current = null;
            currentTariff = Tariff.NONE;
            pending.clear();
        }
    }

    private Session append(int event, Setup setup, Sample p, double meter, Tariff tariff) throws IOException {
        synchronized (LOCK) {
            refresh();
            validate(event, setup, p, meter);
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream data = new DataOutputStream(bytes);
            data.writeByte(FORMAT);
            data.writeByte(event);
            data.writeByte(p.source.ordinal());
            data.writeLong(p.time);
            for (double v : new double[] {p.soc, p.soh, p.min, p.mean, p.max,
                    p.outside, p.odo, p.total, p.session,p.remaining}) data.writeDouble(v);
            data.writeBoolean(p.adbCounter);
            if (event == START) {
                data.writeByte(setup.phases);
                data.writeDouble(setup.nominal);
                data.writeDouble(setup.volts);
                data.writeDouble(setup.amps);
                data.writeDouble(setup.meterStart);
            }
            if (event == FINISH) data.writeDouble(meter);
            if (event == START || event == FINISH) tariff.write(data);
            writeFrame(bytes.toByteArray());
            apply(event, setup, p, meter, tariff);
            return event == FINISH ? completed.get(completed.size() - 1) : snapshot();
        }
    }

    private void writeFrame(byte[] payload) throws IOException {
        long end;
        try (RandomAccessFile output = new RandomAccessFile(file, "rw")) {
            // Only an incomplete trailing frame can lie beyond the committed offset.
            output.setLength(committed);
            output.seek(committed);
            output.writeInt(payload.length);
            output.writeInt(~payload.length);
            output.write(payload);
            output.writeInt(checksum(payload));
            output.getFD().sync();
            end = output.getFilePointer();
        }
        committed = end;
    }

    /** A truncated final frame is recoverable. Never skip a complete damaged record. */
    private void refresh() throws IOException {
        if (file.length() == committed) return;
        try (RandomAccessFile input = new RandomAccessFile(file, "r")) {
            if (input.length() < committed) throw new IOException("Session journal was shortened.");
            input.seek(committed);
            while (input.length() - committed >= 8) {
                int length = input.readInt();
                if (input.readInt() != ~length || length < 1 || length > 187) {
                    throw new IOException("Invalid session frame.");
                }
                if (input.length() - input.getFilePointer() < length + 4) return;
                byte[] payload = new byte[length];
                input.readFully(payload);
                if (input.readInt() != checksum(payload)) throw new IOException("Damaged session record.");
                decode(payload);
                committed = input.getFilePointer();
            }
        }
    }

    private void decode(byte[] payload) throws IOException {
        DataInputStream data = new DataInputStream(new ByteArrayInputStream(payload));
        int format = data.readUnsignedByte();
        int event = data.readUnsignedByte();
        if ((format < 1 || format > FORMAT) || event < START || event > METER) {
            throw new IOException("Unsupported session record.");
        }
        try {
            if (event == METER) {
                long time = data.readLong();
                double energy = data.readDouble();
                if (data.available() != 0) throw new IOException("Unexpected meter fields.");
                replaceMeter(meterIndex(time, energy), energy);
                return;
            }
            int source = data.readUnsignedByte();
            if (source > (format==1 ? 1 : 2)) throw new IOException("Unknown sample source.");
            long time = data.readLong();
            double soc = data.readDouble(), soh = data.readDouble();
            if (format < 6) data.readDouble(); // retired battery current
            double min = data.readDouble(), mean = data.readDouble(), max = data.readDouble();
            double outside = data.readDouble();
            if (format < 6) data.readDouble(); // retired cabin temperature
            double odo = data.readDouble();
            double total = format < 2 ? Double.NaN : data.readDouble();
            double session = format < 2 ? Double.NaN : data.readDouble();
            if (format >= 2 && format < 6) data.readDouble(); // retired throughput
            Sample sample = new Sample(time, soc, soh, min, mean, max, outside, odo,
                    Source.values()[source], total, session,
                    format<3 ? Double.NaN : data.readDouble(),format>=3 && data.readBoolean());
            Setup setup = null;
            if (event == START) {
                int phases = data.readUnsignedByte();
                setup = new Setup(phases == 0 ? "DC" : "AC", data.readDouble(), phases,
                        data.readDouble(), data.readDouble(),format>=4 ? data.readDouble() : Double.NaN);
            }
            double meter = event == FINISH ? data.readDouble() : Double.NaN;
            Tariff tariff = format >= 5 && event != ADD ? Tariff.read(data) : Tariff.NONE;
            if (data.available() != 0) throw new IOException("Unexpected session fields.");
            validate(event, setup, sample, meter);
            apply(event, setup, sample, meter, tariff);
        } catch (IllegalArgumentException invalid) {
            throw new IOException("Invalid session data.", invalid);
        }
    }

    private static int checksum(byte[] payload) {
        CRC32 crc = new CRC32();
        crc.update(payload);
        return (int) crc.getValue();
    }

    static void export(Session session, Writer out) throws IOException {
        out.write("time_utc,source,soc_pct,soh_pct,battery_min_c,battery_mean_c,"
                + "battery_max_c,outside_c,odometer_km,total_consumption_kwh,charge_counter_kwh,remaining_kwh,charge_counter_adb,mode,nominal_kwh,phases,"
                + "supply_volts,supply_amps,meter_start_kwh,meter_end_kwh,battery_method,complete,meter_delta_kwh,battery_estimate_kwh,"
                + "loss_estimate_kwh,loss_estimate_pct,tariff,price_per_kwh,amount_paid,session_cost,meter_estimated,currency\n");
        Setup setup = session.setup;
        for (Sample p : session.points) {
            out.write(Instant.ofEpochMilli(p.time).toString() + "," + p.source.name());
            for (double value : new double[] {p.soc, p.soh, p.min, p.mean,
                    p.max, p.outside, p.odo, p.total, p.session,p.remaining}) out.write("," + cell(value));
            out.write("," + p.adbCounter + "," + setup.mode + "," + cell(setup.nominal) + ","
                    + (setup.phases == 0 ? "" : setup.phases) + "," + cell(setup.volts)
                    + "," + cell(setup.amps) + "," + cell(setup.meterStart) + "," + cell(session.meterEnd())
                    + "," + (Double.isFinite(session.batteryKwh()) ? (session.hasEnergyPair()?"ENERGY_DELTA":"SOC_SOH"):"") + "," + session.complete());
            if (p == session.last() && session.complete()) {
                out.write("," + cell(session.meterKwh) + "," + cell(session.batteryKwh())
                        + "," + cell(session.lossKwh()) + "," + cell(session.lossPercent()));
            } else {
                out.write(",,,,");
            }
            Tariff t = session.tariff;
            out.write("," + t.type.name() + "," + cell(t.rate) + "," + cell(t.paid)
                    + "," + cell(t.cost(session.meterKwh)) + "," + t.estimatedMeter + "," + t.currency + "\n");
        }
    }

    private static String cell(double value) {
        return Double.isFinite(value) ? Double.toString(value) : "";
    }

    private static void positiveOrMissing(double value, String message) {
        check(Double.isNaN(value) || (Double.isFinite(value) && value > 0), message);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new IllegalArgumentException(message);
    }
}

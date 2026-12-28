// Copyright (c) 2026 VantoPlus
// SPDX-License-Identifier: MIT
package io.github.vantoplus.chargexplorer;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;

/** Snapshot at the time of charging. Rates and payments use the same currency. */
final class Tariff {
    enum Type { NONE, OWN, FAST, SLOW }
    static final Tariff NONE = new Tariff(Type.NONE, Double.NaN, Double.NaN, false, "");
    final Type type;
    final String currency;
    final double rate, paid;
    final boolean estimatedMeter;

    Tariff(Type type, double rate, double paid, boolean estimatedMeter, String currency) {
        this.currency = currency.isEmpty() && type == Type.NONE && Double.isNaN(paid) ? "" : Language.currency(currency);
        if (type == null || !valid(rate) || !valid(paid) || (type == Type.NONE && !Double.isNaN(rate))
                || (estimatedMeter && !(rate > 0 && paid > 0))) throw new IllegalArgumentException("Invalid tariff.");
        this.type = type;
        this.rate = rate;
        this.paid = paid;
        this.estimatedMeter = estimatedMeter;
    }
    private static boolean valid(double x) { return Double.isNaN(x) || (Double.isFinite(x) && x >= 0); }

    // Only the energy portion of a bill belongs here. Fees cannot be inferred from a kWh price.
    double inferredKwh() {
        if (!(rate > 0 && paid > 0)) return Double.NaN;
        double kwh = BigDecimal.valueOf(paid).divide(BigDecimal.valueOf(rate), 6, RoundingMode.HALF_UP).doubleValue();
        if (!Double.isFinite(kwh) || kwh <= 0) throw new IllegalArgumentException("Invalid tariff.");
        return kwh;
    }
    double cost(double kwh) {
        if (Double.isFinite(paid)) return paid;
        if (!Double.isFinite(rate) || !Double.isFinite(kwh)) return Double.NaN;
        return BigDecimal.valueOf(rate).multiply(BigDecimal.valueOf(kwh)).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
    Tariff withEstimate(boolean estimate) { return new Tariff(type,rate,paid,estimate,currency); }
    void write(DataOutputStream out) throws IOException {
        out.writeByte(type.ordinal());
        out.writeDouble(rate);
        out.writeDouble(paid);
        out.writeBoolean(estimatedMeter);
        out.writeUTF(currency);
    }
    static Tariff read(DataInputStream in) throws IOException {
        int id = in.readUnsignedByte();
        if (id >= Type.values().length) throw new IOException("Unknown tariff.");
        return new Tariff(Type.values()[id], in.readDouble(), in.readDouble(), in.readBoolean(), in.readUTF());
    }
}

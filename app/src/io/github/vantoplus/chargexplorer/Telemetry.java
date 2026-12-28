// Copyright (c) 2026 VantoPlus
// SPDX-License-Identifier: MIT
package io.github.vantoplus.chargexplorer;

import java.io.IOException;

/**
 * Optional, read-only boundary. A provider supplies an original observation
 * time in UTC milliseconds. Receipt time alone cannot establish freshness.
 * The offline application ships without a vehicle provider.
 */
interface Telemetry {
    enum Metric { SOC_PERCENT, SOH_PERCENT, LOW_C, AVERAGE_C, HIGH_C,
                  OUTDOOR_C, ODOMETER_KM, VOLTS, CHARGE_ENERGY_KWH }
    enum Quality { MEASURED, ESTIMATED, MISSING }

    final class Reading {
        final Metric metric;
        final String source;
        final long observedAt, receivedAt;
        final double value;
        final Quality quality;

        Reading(Metric metric, String source, long observedAt, long receivedAt,
                double value, Quality quality) {
            if (metric == null || quality == null || source == null || source.trim().isEmpty()
                    || receivedAt < 0 || observedAt < -1 || observedAt > receivedAt) {
                throw new IllegalArgumentException("Invalid observation metadata.");
            }
            if (quality == Quality.MISSING ? !Double.isNaN(value) : !Double.isFinite(value)) {
                throw new IllegalArgumentException("Invalid observation value.");
            }
            this.metric = metric;
            this.source = source;
            this.observedAt = observedAt;
            this.receivedAt = receivedAt;
            this.value = value;
            this.quality = quality;
        }

        /** Only validated measurements may be candidates for automatic input. */
        boolean freshMeasurement(long now, long maxAge) {
            if (quality != Quality.MEASURED || observedAt < 0 || now < receivedAt
                    || maxAge < 0 || now - observedAt > maxAge) return false;
            switch (metric) {
                case SOC_PERCENT: return value >= 0 && value <= 100;
                case SOH_PERCENT: return value > 0 && value <= 100;
                case ODOMETER_KM: case CHARGE_ENERGY_KWH: return value >= 0;
                case VOLTS: return value > 0;
                case LOW_C: case AVERAGE_C: case HIGH_C: case OUTDOOR_C:
                    return value >= -100 && value <= 150;
                default: return true;
            }
        }
    }

    Reading read(Metric metric) throws IOException;
}

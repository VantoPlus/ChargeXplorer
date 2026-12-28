// Copyright (c) 2026 VantoPlus
// SPDX-License-Identifier: MIT
package io.github.vantoplus.chargexplorer;

import static io.github.vantoplus.chargexplorer.Telemetry.*;

public final class TelemetryTest {
    public static void main(String[] args) {
        Reading zero = new Reading(Metric.SOC_PERCENT, "fixture", 400, 500, 0, Quality.MEASURED);
        assert zero.freshMeasurement(600, 200);
        assert !zero.freshMeasurement(601, 200);
        assert !zero.freshMeasurement(499, 200);
        assert !new Reading(Metric.SOC_PERCENT, "fixture", -1, 500, 70,
                Quality.MEASURED).freshMeasurement(501, 1000);
        assert !new Reading(Metric.SOC_PERCENT, "fixture", 500, 500, 101,
                Quality.MEASURED).freshMeasurement(501, 1000);
        assert !new Reading(Metric.AVERAGE_C, "fixture", 500, 501, 20,
                Quality.ESTIMATED).freshMeasurement(502, 200);
        assert !new Reading(Metric.AVERAGE_C, "fixture", -1, 500, Double.NaN,
                Quality.MISSING).freshMeasurement(502, 200);
        System.out.println("Telemetry contract tests passed.");
    }
}

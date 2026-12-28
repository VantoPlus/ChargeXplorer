// Copyright (c) 2026 VantoPlus
// SPDX-License-Identifier: MIT
package io.github.vantoplus.chargexplorer;

final class ReportName {
    static final String PREFIX = "ChargeXplorer-" + AppInfo.VERSION + "-";

    static boolean valid(String name) {
        return name != null && name.startsWith(PREFIX)
                && name.substring(PREFIX.length()).matches("[0-9]{8}-[0-9]{6}-[a-f0-9]{8}[.]txt");
    }
}

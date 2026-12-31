// Copyright (c) 2026 VantoPlus
// SPDX-License-Identifier: MIT
package io.github.vantoplus.chargexplorer;

import java.time.*;
import java.time.format.*;
import java.util.Locale;

final class RecordTime {
    static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.uuuu", Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT);
    static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter INPUT = DateTimeFormatter.ofPattern("HH:mm[:ss]", Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT);

    static long parse(String date, String time, ZoneId zone) {
        LocalDateTime stamp = LocalDate.parse(date.trim(), DATE).atTime(LocalTime.parse(time.trim(), INPUT));
        if (zone.getRules().getValidOffsets(stamp).size() != 1) throw new DateTimeException("Clock change");
        return stamp.atZone(zone).toInstant().toEpochMilli();
    }
}

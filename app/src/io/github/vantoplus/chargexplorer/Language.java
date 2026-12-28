// Copyright (c) 2026 VantoPlus
// SPDX-License-Identifier: MIT
package io.github.vantoplus.chargexplorer;

final class Language {
    static final String[] TAGS = {"en","ru","de","fr","es","pt","zh","ko","ja"};

    static final String[] CURRENCIES = {"USD","\u0420\u0423\u0411","EUR","EUR","EUR","BRL","CNY","KRW","JPY"};

    static String currency(String text) {
        String code = text.trim().toUpperCase(java.util.Locale.ROOT);
        if (!code.matches("[\\p{L}]{3}")) throw new IllegalArgumentException("Invalid currency.");
        return code;
    }

    static int index(String saved, boolean legacyRussian) {
        if (saved == null) return legacyRussian ? 1 : 0;
        for (int i = 0; i < TAGS.length; i++) if (TAGS[i].equals(saved)) return i;
        return 0;
    }
}

package com.nageoffer.ai.reagent.infra.util;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class LogSafe {
    private static final int DEFAULT_MAX = 500;

    public static String preview(String raw) {
        return preview(raw, DEFAULT_MAX);
    }

    public static String preview(String raw, int max) {
        if (raw == null) {
            return null;
        }
        if (raw.length() <= max) {
            return raw;
        }
        return raw.substring(0, max) + "...(truncated, total" + raw.length() + " chars)";
    }
}

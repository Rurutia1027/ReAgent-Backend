package com.nageoffer.ai.reagent.infra.util;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.util.regex.Pattern;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class LLMResponseCleaner {
    private static final String FENCE = "```";
    private static final Pattern LEADING_CODE_FENCE = Pattern.compile("^```[\\w-]*\\s*\\n?");
    private static final Pattern TRAILING_CODE_FENCE = Pattern.compile("\\n?```\\s*$");

    public static String stripMarkdownCodeFence(String raw) {
        if (raw == null) {
            return null;
        }
        String cleaned = raw.trim();
        if (!cleaned.startsWith(FENCE)) {
            return TRAILING_CODE_FENCE.matcher(cleaned).replaceFirst("").trim();
        }
        cleaned = LEADING_CODE_FENCE.matcher(cleaned).replaceFirst("");
        int closing = cleaned.lastIndexOf(FENCE);
        return (closing < 0 ? cleaned : cleaned.substring(0, closing)).trim();
    }
}

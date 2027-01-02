package com.nageoffer.ai.reagent.infra.enums;

import lombok.Getter;

@Getter
public enum Tier {

    FAST("fast"),

    STANDARD("standard"),

    DEEP("deep");

    private final String key;

    Tier(String key) {
        this.key = key;
    }
}

package com.nageoffer.ai.reagent.infra.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ModelProvider {

    OLLAMA("ollama"),

    BAI_LIAN("bailian"),

    SILICON_FLOW("siliconflow"),

    AI_HUB_MIX("aihubmix"),

    DEEP_SEEK("deepseek"),

    HUNYUAN("hunyuan"),

    KIMI("kimi"),

    ZHIPU("zhipu"),

    MINIMAX("minimax"),

    ZENMUX("zenmux"),

    ZENMUX_ANTHROPIC("zenmux-anthropic"),

    NOOP("noop");

    private final String id;

    public boolean matches(String provider) {
        return provider != null && provider.equalsIgnoreCase(id);
    }
}

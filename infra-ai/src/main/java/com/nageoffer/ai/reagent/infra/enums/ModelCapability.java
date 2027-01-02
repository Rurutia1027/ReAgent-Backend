package com.nageoffer.ai.reagent.infra.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ModelCapability {
    CHAT("Chat"),
    EMBEDDING("Embedding"),
    RERANK("Rerank"),
    JEV("Jev");
    private final String displayName;
}

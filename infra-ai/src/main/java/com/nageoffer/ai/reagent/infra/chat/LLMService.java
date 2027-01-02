package com.nageoffer.ai.reagent.infra.chat;

import com.nageoffer.ai.reagent.framework.convention.ChatRequest;
import com.nageoffer.ai.reagent.infra.enums.Tier;

public interface LLMService {
    String chat(ChatRequest request);

    String chat(ChatRequest request, Tier tier);

    String chat(ChatRequest request, Tier tier, String preferredModelId);

    StreamCancellationHandle streamChat(ChatRequest request, StreamCallback callback);
}

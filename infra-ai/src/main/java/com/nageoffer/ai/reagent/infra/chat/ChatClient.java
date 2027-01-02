package com.nageoffer.ai.reagent.infra.chat;

import com.nageoffer.ai.reagent.framework.convention.ChatRequest;
import com.nageoffer.ai.reagent.infra.model.ModelTarget;

public interface ChatClient {
    String provider();

    String chat(ChatRequest request, ModelTarget target);

    StreamCancellationHandles streamChat(ChatRequest request, StreamCallback callback,
                                        ModelTarget target);
}

package com.nageoffer.ai.reagent.infra.chat;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.nageoffer.ai.reagent.framework.convention.ChatRequest;
import com.nageoffer.ai.reagent.framework.trace.RagStreamTraceSupport;
import com.nageoffer.ai.reagent.infra.model.ModelTarget;
import lombok.extern.slf4j.Slf4j;
import okhttp3.OkHttpClient;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;

@Slf4j
public abstract class AbstractOpenAIStyleChatClient implements ChatClient {
    @Autowired
    private OkHttpClient syncHttpClient;

    @Autowired
    private OkHttpClient streamingHttpClient;

    @Autowired
    private Executor modelStreamExecutor;

    @Autowired
    private RagStreamTraceSupport streamTraceSupport;

    protected Gson gson = new Gson();

    private final Map<Long, OkHttpClient> syncClientByTimeout = new ConcurrentHashMap<>();

    // === sub-classes methods ===
    protected boolean isReasoningEnabledForStream(ChatRequest request) {
        return Boolean.TRUE.equals(request.getThinking());
    }

    protected boolean supportsEnableThinkingParam() {
        return false;
    }

    protected void customizeRequestBody(JsonObject body, ChatRequest request) {
        if (supportsEnableThinkingParam()) {
            body.addProperty("enable_thinking", Boolean.TRUE.equals(request.getThinking()));
        }
    }

    protected boolean requiresApiKey() {
        return true;
    }

    protected String doChat(ChatRequest request, ModelTarget target) {
        return null;
    }

    @Override
    public String provider() {
        return "";
    }

    public String chat(ChatRequest request, ModelTarget target) {
        return "";
    }

    protected StreamCancellationHandle doStreamChat(ChatRequest request,
                                                    StreamCallback callback,
                                                    ModelTarget target) {
        return null;
    }
}

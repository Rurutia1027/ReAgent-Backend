package com.nageoffer.ai.reagent.infra.chat;

import cn.hutool.core.collection.CollUtil;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.nageoffer.ai.reagent.framework.convention.ChatMessage;
import com.nageoffer.ai.reagent.framework.convention.ChatRequest;
import com.nageoffer.ai.reagent.framework.trace.RagStreamTraceSupport;
import com.nageoffer.ai.reagent.infra.config.AIModelProperties;
import com.nageoffer.ai.reagent.infra.enums.ModelCapability;
import com.nageoffer.ai.reagent.infra.http.HttpMediaTypes;
import com.nageoffer.ai.reagent.infra.http.HttpResponseHelper;
import com.nageoffer.ai.reagent.infra.http.ModelClientErrorType;
import com.nageoffer.ai.reagent.infra.http.ModelClientException;
import com.nageoffer.ai.reagent.infra.http.ModelUrlResolver;
import com.nageoffer.ai.reagent.infra.http.UpstreamError;
import com.nageoffer.ai.reagent.infra.model.ModelTarget;
import com.nageoffer.ai.reagent.infra.trace.ModelGenerationSpans;
import lombok.extern.slf4j.Slf4j;
import okhttp3.Call;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okio.BufferedSource;
import org.springframework.beans.factory.annotation.Autowired;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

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
        return ModelGenerationSpans.trace(ModelCapability.CHAT,
                target.candidate().getProvider(),
                target.candidate().getModel(), () -> sendChat(request, target));
    }

    private String sendChat(ChatRequest request, ModelTarget target) {
        AIModelProperties.ProviderConfig provider =
                HttpResponseHelper.requireProvider(target, provider());
        if (requiresApiKey()) {
            HttpResponseHelper.requireApiKey(provider, provider());
        }

        JsonObject reqBody = buildRequestBody(request, target, false);
        Request requestHttp = newAuthorizedRequest(provider, target)
                .post(RequestBody.create(reqBody.toString(), HttpMediaTypes.JSON))
                .build();

        Call httpCall = resolveSyncClient(target.timeoutMs()).newCall(requestHttp);
        JsonObject respJson;
        try (Response response = httpCall.execute()) {
            if (!response.isSuccessful()) {
                UpstreamError error = UpstreamError.read(response);
                throw new ModelClientException(provider() + " Sync failed: " + error,
                        error.errorType(), response.code());
            }
            respJson = HttpResponseHelper.parseJson(response.body(), provider());
        } catch (IOException e) {
            throw new ModelClientException(provider() + " Sync failed " + e.getMessage(),
                    ModelClientErrorType.NETWORK_ERROR, null, e);
        }

        ModelGenerationSpans.writeUsage(respJson);
        return extractChatContent(respJson);
    }

    private Request.Builder newAuthorizedRequest(AIModelProperties.ProviderConfig provider,
                                                 ModelTarget target) {
        Request.Builder builder = new Request.Builder()
                .url(ModelUrlResolver.resolveUrl(provider, target.candidate(),
                        ModelCapability.CHAT));
        if (requiresApiKey()) {
            builder.addHeader("Authorization", "Bearer " + provider.getApiKey());
        }
        return builder;
    }

    private OkHttpClient resolveSyncClient(Long timeoutMs) {
        if (timeoutMs == null) {
            return syncHttpClient;
        }
        return syncClientByTimeout.computeIfAbsent(timeoutMs, ms -> syncHttpClient.newBuilder()
                .readTimeout(ms, TimeUnit.MILLISECONDS)
                .callTimeout(ms, TimeUnit.MILLISECONDS)
                .build());
    }

    protected StreamCancellationHandle doStreamChat(ChatRequest request,
                                                    StreamCallback callback,
                                                    ModelTarget target) {
        AIModelProperties.ProviderConfig provider =
                HttpResponseHelper.requireProvider(target, provider());
        if (requiresApiKey()) {
            HttpResponseHelper.requireApiKey(provider, provider());
        }

        JsonObject reqBody = buildRequestBody(request, target, true);
        Request streamRequest = newAuthorizedRequest(provider, target)
                .post(RequestBody.create(reqBody.toString(), HttpMediaTypes.JSON))
                .addHeader("Accept", "text/event-stream")
                .build();

        Call call = streamingHttpClient.newCall(streamRequest);
        boolean reasoningEnabled = isReasoningEnabledForStream(request);
        RagStreamTraceSupport.StreamSpan span =
                streamTraceSupport.beginStreamNode(provider() + "-stream-chat",
                        "LLM_PROVIDER");
        StreamSpanCallback wrappedCallback;
        try {
            wrappedCallback = new StreamSpanCallback(callback, span);
            StreamCancellationHandle inner = StreamAsyncExecutor.submit(
                    modelStreamExecutor,
                    call,
                    wrappedCallback,
                    cancelled -> doStream(call, wrappedCallback, cancelled, reasoningEnabled));
            return () -> {
                try {
                    inner.cancel();
                    ;
                } finally {
                    wrappedCallback.onCancel();
                }
            };
        } finally {
            span.detach();
        }
    }

    private void doStream(Call call, StreamCallback callback, AtomicBoolean cancelled,
                          boolean reasoningEnabled) {
        try (Response response = call.execute()) {
            if (!response.isSuccessful()) {
                UpstreamError error = UpstreamError.read(response);
                throw new ModelClientException(provider() + " Stream request failed: "
                        + error, error.errorType(), response.code());
            }
            ResponseBody body = response.body();
            BufferedSource source = body.source();
            boolean completed = false;
            while (!cancelled.get()) {
                String line = source.readUtf8Line();
                if (line == null) {
                    break;
                }
                if (line.isBlank()) {
                    continue;
                }
                try {
                    OpenAIStyleSseParser.ParsedEvent event =
                            OpenAIStyleSseParser.parseLine(line, gson, reasoningEnabled);
                    if (event.hasContent()) {
                        callback.onContent(event.content());
                    }
                    if (event.completed()) {
                        callback.onComplete();
                        completed = true;
                        break;
                    }
                } catch (Exception e) {
                    log.warn("{} Stream response parsed failed: line: {}", provider(), line,
                            e);
                }
            }

            if (cancelled.get()) {
                log.info("{} Stream response has been cancelled", provider());
                return;
            }

            if (!completed) {
                throw new ModelClientException(provider() + " Stream response failure end ",
                        ModelClientErrorType.INVALID_RESPONSE, null);
            }
        } catch (Exception e) {
            if (!cancelled.get()) {
                callback.onError(e);
            } else {
                log.info("{} stream response cancel exception: {}", provider(), e.getMessage());
            }
        }
    }

    private String extractChatContent(JsonObject respJson) {
        if (respJson == null || !respJson.has("choices")) {
            throw new ModelClientException(provider() + " response missing choices",
                    ModelClientErrorType.INVALID_RESPONSE, null);
        }
        JsonArray choices = respJson.getAsJsonArray("choices");
        if (choices == null || choices.isEmpty()) {
            throw new ModelClientException(provider() + " response choices null",
                    ModelClientErrorType.INVALID_RESPONSE, null);
        }
        JsonObject choice0 = choices.get(0).getAsJsonObject();
        if (choice0 == null || !choice0.has("message")) {
            throw new ModelClientException(provider() + " response missing message",
                    ModelClientErrorType.INVALID_RESPONSE, null);
        }
        JsonObject message = choice0.getAsJsonObject("message");
        if (message == null || !message.has("content") || message.get("content").isJsonNull()) {
            throw new ModelClientException(provider() + " missing content",
                    ModelClientErrorType.INVALID_RESPONSE, null);
        }
        String content = message.get("content").getAsString();
        if (content.isBlank()) {
            throw new ModelClientException(provider() + " response content is empty",
                    ModelClientErrorType.INVALID_RESPONSE, null);
        }
        return content;
    }

    protected JsonObject buildRequestBody(ChatRequest request, ModelTarget target,
                                          boolean stream) {
        JsonObject body = new JsonObject();
        body.addProperty("model", HttpResponseHelper.requireModel(target, provider()));
        if (stream) {

        }

        body.add("messages", buildMessages(request));

        if (request.getTemperature() != null) {
            body.addProperty("temperature", request.getTemperature());
        }

        if (request.getTopP() != null) {
            body.addProperty("top_p", request.getTopP());
        }

        if (request.getTopK() != null) {
            body.addProperty("top_k", request.getTopK());
        }

        if (request.getMaxTokens() != null) {
            body.addProperty("max_tokens", request.getMaxTokens());
        }

        if (Boolean.TRUE.equals(request.getJsonOutput())) {
            JsonObject format = new JsonObject();
            format.addProperty("type", "json_object");
            body.add("response_format", format);
        }

        customizeRequestBody(body, request);
        return body;
    }

    private JsonArray buildMessages(ChatRequest request) {
        JsonArray arr = new JsonArray();
        List<ChatMessage> messages = request.getMessages();
        if (CollUtil.isNotEmpty(messages)) {
            for (ChatMessage m : messages) {
                JsonObject msg = new JsonObject();
                msg.addProperty("role", toOpenAiRole(m.getRole()));
                msg.addProperty("content", m.getContent());
                arr.add(msg);
            }
        }
        return arr;
    }

    private String toOpenAiRole(ChatMessage.Role role) {
        return switch (role) {
            case SYSTEM -> "system";
            case USER -> "user";
            case ASSISTANT -> "assistant";
        };
    }
}

package com.nageoffer.ai.reagent.infra.trace;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.nageoffer.ai.reagent.infra.enums.ModelCapability;
import com.nageoffer.ai.reagent.infra.http.ModelClientException;
import io.opentelemetry.api.GlobalOpenTelemetry;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.context.Context;
import io.opentelemetry.context.ContextKey;
import io.opentelemetry.context.Scope;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.function.Supplier;

public final class ModelGenerationSpans {
    private static final String INSTRUMENTATION_SCOPE = "com.nageoffer.ai.ragent.infra";

    public static final AttributeKey<String> PURPOSE = AttributeKey.stringKey("ragent" +
            ".generation.purpose");

    public static final String PURPOSE_QUERY_REWRITE = "query_rewrite";
    public static final String PURPOSE_INTENT_CLASSIFY = "intent_classify";
    public static final String PURPOSE_AMBIGUITY_CHECK = "ambiguity_check";
    public static final String PURPOSE_EMBEDDING = "embedding";
    public static final String PURPOSE_RERANK = "rerank";

    public static final String PURPOSE_UNKNOWN = "unknown";

    private static final ContextKey<String> PURPOSE_IN_CONTEXT = ContextKey.named("ragent" +
            ".generation.purpose");
    private static final ContextKey<List<DeferredGeneration>> DEFERRED = ContextKey.named(
            "ragent.generation.deferred");
    private static final ContextKey<AtomicReference<String>> DEFERRED_USAGE =
            ContextKey.named("ragent.generation.deferred_usage");
    private static final AttributeKey<String> OBSERVATION_TYPE = AttributeKey.stringKey(
            "langfuse.observation.type");
    private static final AttributeKey<String> USAGE_DETAILS = AttributeKey.stringKey(
            "langfuse.obsesrvation.usage_details");
    private static final AttributeKey<String> PROVIDER_NAME = AttributeKey.stringKey("gen_ai" +
            ".provider.name");
    private static final AttributeKey<String> REQUEST_MODEL = AttributeKey.stringKey("gen_ai" +
            ".request.model");
    private static final AttributeKey<String> ERROR_TYPE = AttributeKey.stringKey("error" +
            ".type");

    private ModelGenerationSpans() {

    }

    public static Context withPurpose(Context context, String purpose) {
        return context.with(PURPOSE_IN_CONTEXT, purpose);
    }

    public static Context withDeferred(Context context, List<DeferredGeneration> sink) {
        return context.with(DEFERRED, sink);
    }

    public static <T> T trace(ModelCapability capability, String provider, String model,
                              Supplier<T> call) {
        Context parent = Context.current();
        boolean traced = Span.fromContext(parent).getSpanContext().isValid();
        List<DeferredGeneration> sink = parent.get(DEFERRED);
        if (!traced && sink == null) {
            return call.get();
        }
        String operation = switch (capability) {
            case CHAT -> "chat";
            case EMBEDDING -> "embeddings";
            case RERANK -> "rerank";
            case JEV -> "jev";
        };
        String purpose = switch (capability) {
            case EMBEDDING -> PURPOSE_EMBEDDING;
            case RERANK -> PURPOSE_RERANK;
            case CHAT, JEV -> parent.get(PURPOSE_IN_CONTEXT);
        };

        String spanName = model == null ? operation : operation + " " + model;
        String resolvedPurpose = purpose == null ? PURPOSE_UNKNOWN : purpose;
        if (!traced) {
            return defer(sink, parent, spanName, resolvedPurpose, provider, model, call);
        }
        return traceUser(parent, spanName, resolvedPurpose, provider, model,
                span -> call.get());

    }

    private static <T> T defer(List<DeferredGeneration> sink, Context parent,
                               String spanName, String purpose, String provider,
                               String model, Supplier<T> call) {
        AtomicReference<String> usage = new AtomicReference<>();
        Instant startedAt = Instant.now();
        String errorType = null;
        try (Scope ignored = parent.with(DEFERRED_USAGE, usage).makeCurrent()) {
            return call.get();
        } catch (RuntimeException e) {
            errorType = errorType(e);
            throw e;
        } finally {
            sink.add(new DeferredGeneration(spanName, purpose, provider, model, startedAt,
                    Instant.now(), usage.get(), errorType));
        }
    }

    public static void replay(Context parent, DeferredGeneration generation) {
        Span span = GlobalOpenTelemetry.getTracer(INSTRUMENTATION_SCOPE)
                .spanBuilder(generation.spanName())
                .setParent(parent)
                .setStartTimestamp(generation.startedAt())
                .startSpan();
        describe(span, generation.purpose(), generation.provider(), generation.model());
        if (generation.usageDetails() != null) {
            span.setAttribute(USAGE_DETAILS, generation.usageDetails());
        }

        if (generation.errorType() != null) {
            span.setStatus(StatusCode.ERROR);
            span.setAttribute(ERROR_TYPE, generation.errorType());
        }

        span.end(generation.endedAt());
    }

    public static <T> T traceUser(Context parent, String spanName, String purpose,
                                  String provider, String model, Function<Span, T> call) {
        Span span = GlobalOpenTelemetry.getTracer(INSTRUMENTATION_SCOPE)
                .spanBuilder(spanName)
                .setParent(parent)
                .startSpan();
        describe(span, purpose, provider, model);
        try (Scope ignored = parent.with(span).makeCurrent()) {
            return call.apply(span);
        } catch (RuntimeException e) {
            span.setStatus(StatusCode.ERROR);
            span.setAttribute(ERROR_TYPE, errorType(e));
            span.recordException(e);
            throw e;
        } finally {
            span.end();
        }
    }

    private static void describe(Span span, String purpose, String provider, String model) {
        span.setAttribute(OBSERVATION_TYPE, "generation");
        span.setAttribute(PURPOSE, purpose);
        if (provider != null) {
            span.setAttribute(PROVIDER_NAME, provider);
        }
        if (model != null) {
            span.setAttribute(REQUEST_MODEL, model);
        }
    }

    private static String errorType(RuntimeException e) {
        return e instanceof ModelClientException ex && ex.getErrorType() != null
                ? ex.getErrorType().name().toLowerCase(Locale.ROOT) : e.getClass().getName();
    }

    public static void writeUsage(JsonObject response) {
        Span span = Span.current();
        AtomicReference<String> deferred = Context.current().get(DEFERRED_USAGE);
        if ((!span.isRecording() && deferred == null) || response == null
                || !(response.get("usage") instanceof JsonObject usage)) {
            return;
        }
        Integer input = intOf(usage, "prompt_tokens", "input_tokens");
        Integer output = intOf(usage, "completion_tokens", "output_tokens");
        Integer total = intOf(usage, "total_tokens");
        JsonObject prompt = usage.get("prompt_tokens_details") instanceof JsonObject value ?
                value : new JsonObject();
        String details = usageDetails(input == null && output == null ? total : input,
                output, intOf(prompt, "cached_tokens"), intOf(prompt, "cache_write_tokens"),
                total);
        if (details == null) {
            return;
        }
        if (span.isRecording()) {
            span.setAttribute(USAGE_DETAILS, details);
        } else {
            deferred.set(details);
        }
    }

    public static void writeUsage(Span span, Integer input, Integer output, Integer cached,
                                  Integer cacheWrite, Integer total) {
        String details = usageDetails(input, output, cached, cacheWrite, total);
        if (details != null) {
            span.setAttribute(USAGE_DETAILS, details);
        }
    }

    private static String usageDetails(Integer input, Integer output, Integer cached,
                                       Integer cacheWrite, Integer total) {
        JsonObject details = new JsonObject();
        if (input != null) {
            int safeCached = cached == null ? 0 : Math.max(0, Math.min(cached, input));
            int safeWrite = cacheWrite == null ? 0 : Math.max(0, Math.min(cacheWrite,
                    input - safeCached));
            details.addProperty("input", input - safeCached - safeWrite);
            if (cached != null) {
                details.addProperty("input_cached_tokens", safeCached);
            }

            if (cacheWrite != null) {
                details.addProperty("cache_creation_input_tokens", safeWrite);
            }
        }
        if (output != null) {
            details.addProperty("output", output);
        }
        if (total != null) {
            details.addProperty("total", total);
        }
        return details.isEmpty() ? null : details.toString();
    }

    public record DeferredGeneration(String spanName, String purpose, String provider,
                                     String model, Instant startedAt, Instant endedAt,
                                     String usageDetails, String errorType) {
    }

    private static Integer intOf(JsonObject json, String... keys) {
        for (String key : keys) {
            JsonElement value = json.get(key);
            if (value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
                return value.getAsInt();
            }
        }
        return null;
    }
}

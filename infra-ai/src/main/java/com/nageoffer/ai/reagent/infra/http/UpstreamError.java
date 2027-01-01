package com.nageoffer.ai.reagent.infra.http;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import okhttp3.Response;
import org.jspecify.annotations.NonNull;

import java.util.Set;

public record UpstreamError(int status, String code, String type, String param,
                            String requestId) {
    private static final Set<String> CONTENT_REJECTED_CODES = Set.of("data_inspection_failed",
            "DataInspectionFailed");

    public static UpstreamError read(Response response) {
        String body = response.body().toString();
        return parse(response.code(), body, response.header("x-request-id"));
    }

    static UpstreamError parse(int status, String body, String headerRequestId) {
        JsonObject root = parseObject(body);
        JsonObject error = root.has("error") &&
                root.get("error").isJsonObject() ? root.getAsJsonObject("error") : root;
        String requestId = text(root, "request_id");
        return new UpstreamError(status, text(error, "code"),
                text(error, "type"), text(error, "param"),
                requestId != null ? requestId : headerRequestId);
    }

    public ModelClientErrorType errorType() {
        return code != null && CONTENT_REJECTED_CODES.contains(code)
                ? ModelClientErrorType.CONTENT_REJECTED
                : ModelClientErrorType.fromHttpStatus(status);
    }

    @Override
    public @NonNull String toString() {
        return "HTTP " + status + " code=" + dash(code)
                + " type=" + dash(type) + " param="
                + dash(param) + " request_id=" + dash(requestId);
    }

    private static JsonObject parseObject(String body) {
        try {
            JsonElement element = JsonParser.parseString(body);
            return element.isJsonObject() ? element.getAsJsonObject() : new JsonObject();
        } catch (RuntimeException e) {
            return new JsonObject();
        }
    }

    private static String text(JsonObject object, String key) {
        JsonElement value = object.get(key);
        return value != null && value.isJsonPrimitive() ? value.getAsString() : null;
    }

    private static String dash(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }
}

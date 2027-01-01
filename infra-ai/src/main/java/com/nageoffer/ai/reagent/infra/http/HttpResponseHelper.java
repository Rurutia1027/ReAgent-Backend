package com.nageoffer.ai.reagent.infra.http;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.nageoffer.ai.reagent.infra.config.AIModelProperties;
import com.nageoffer.ai.reagent.infra.model.ModelTarget;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import okhttp3.ResponseBody;

import java.io.IOException;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class HttpResponseHelper {

    private static final Gson GSON = new Gson();

    public static JsonObject parseJson(ResponseBody body, String label) throws IOException {
        if (body == null) {
            throw new ModelClientException(label + " Response Empty",
                    ModelClientErrorType.INVALID_RESPONSE, null);
        }
        String content = body.string();
        return GSON.fromJson(content, JsonObject.class);
    }

    public static AIModelProperties.ProviderConfig requireProvider(ModelTarget target,
                                                                   String label) {
        if (target == null || target.provider() == null) {
            throw new IllegalStateException(label + " Provider Missing");
        }
        return target.provider();
    }


    public static void requireApiKey(AIModelProperties.ProviderConfig provider, String label) {
        if (provider.getApiKey() == null || provider.getApiKey().isBlank()) {
            throw new IllegalStateException(label + " API Key Missing");
        }
    }

    public static String requireModel(ModelTarget target, String label) {
        if (target == null || target.candidate() == null || target.candidate().getModel() == null) {
            throw new IllegalStateException(label + " Model Name Missing");
        }
        return target.candidate().getModel();
    }
}

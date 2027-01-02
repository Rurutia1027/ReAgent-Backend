package com.nageoffer.ai.reagent.infra.http;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import okhttp3.MediaType;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class HttpMediaTypes {
    public static final MediaType JSON = MediaType.get("application/json; charset=utf-8");
}

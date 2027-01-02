package com.nageoffer.ai.reagent.infra.vlm;

public interface VlmService {
    String describeImage(byte[] imageBytes, String mime, String prompt,
                         Integer maxOutputTokens);
}

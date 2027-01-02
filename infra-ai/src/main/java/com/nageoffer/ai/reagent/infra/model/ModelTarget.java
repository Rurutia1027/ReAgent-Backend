package com.nageoffer.ai.reagent.infra.model;

import com.nageoffer.ai.reagent.infra.config.AIModelProperties;

public record ModelTarget(
        String id,
        AIModelProperties.ModelCandidate candidate,
        AIModelProperties.ProviderConfig provider,
        Long timeoutMs
) {

}

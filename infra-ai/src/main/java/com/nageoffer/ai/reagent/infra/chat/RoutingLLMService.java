package com.nageoffer.ai.reagent.infra.chat;

import com.nageoffer.ai.reagent.framework.convention.ChatRequest;
import com.nageoffer.ai.reagent.infra.enums.Tier;
import com.nageoffer.ai.reagent.infra.model.ModelHealthStore;
import com.nageoffer.ai.reagent.infra.model.ModelRoutingExecutor;
import com.nageoffer.ai.reagent.infra.model.ModelSelector;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@Primary
public class RoutingLLMService implements LLMService {
    private static final String STREAM_INTERRUPTED_MESSAGE = "Stream request suspended!";
    private static final String STREAM_NO_PROVIDER_MESSAGE = "No LLM Providers available!";
    private static final String STREAM_START_FAILED_MESSAGE = "Stream request start failed!";
    private static final String STREAM_TIMEOUT_MESSAGE = "First stream packet timeout!";
    private static final String STREAM_NO_CONTENT_MESSAGE = "No response for stream request!";
    private static final String STREAM_ALL_FAILED_MESSAGE = "LLM invokes failed, please try " +
            "again...";

    private final ModelSelector selector;
    private final ModelHealthStore healthStore;
    private final ModelRoutingExecutor executor;
    private final LlmFirstPacketProbe firstPacketProbe;
    private final Map<String, ChatClient> clientsByProvider;


    public RoutingLLMService(
            ModelSelector selector,
            ModelHealthStore healthStore,
            ModelRoutingExecutor executor,
            LlmFirstPacketProbe firstPacketProbe,
            List<ChatClient> clients) {
        this.selector = selector;
        this.healthStore = healthStore;
        this.executor = executor;
        this.firstPacketProbe = firstPacketProbe;
        this.clientsByProvider = clients.stream()
                .collect(Collectors.toMap(ChatClient::provider, Function.identity()));
    }

    @Override
    public String chat(ChatRequest request) {
        return "";
    }

    @Override
    public String chat(ChatRequest request, Tier tier) {
        return "";
    }

    @Override
    public String chat(ChatRequest request, Tier tier, String preferredModelId) {
        return "";
    }

    @Override
    public StreamCancellationHandle streamChat(ChatRequest request, StreamCallback callback) {
        return null;
    }
}

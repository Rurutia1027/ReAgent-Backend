package com.nageoffer.ai.reagent.infra.chat;

import com.nageoffer.ai.reagent.framework.convention.GroundingChunk;
import com.nageoffer.ai.reagent.framework.convention.SourceRef;

import java.util.List;

public interface StreamCallback {
    default void onReplyToMessage(String messageId) {}
    void onContent(String content);
    default void onThinking(String content) {}
    default void onSources(List<SourceRef> sources) {}
    default void onGroupingChunks(List<GroundingChunk> chunks) {}
    void onComplete();
    void onError(Throwable error);
}

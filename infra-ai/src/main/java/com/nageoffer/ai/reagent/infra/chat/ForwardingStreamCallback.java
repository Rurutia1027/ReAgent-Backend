package com.nageoffer.ai.reagent.infra.chat;

import com.nageoffer.ai.reagent.framework.convention.GroundingChunk;
import com.nageoffer.ai.reagent.framework.convention.SourceRef;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

public abstract class ForwardingStreamCallback implements StreamCallback {
    private final StreamCallback delegate;
    private final AtomicBoolean finished = new AtomicBoolean(false);
    private final AtomicBoolean firstContentSeen = new AtomicBoolean(false);

    protected ForwardingStreamCallback(StreamCallback delegate) {
        this.delegate = delegate;
    }

    @Override
    public void onContent(String content) {
        if (firstContentSeen.compareAndSet(false, true)) {
            try {
                onFirstContent();
            } catch (Throwable e) {
                // ignore
            }
        }
        delegate.onContent(content);
    }

    @Override
    public void onThinking(String content) {
        delegate.onThinking(content);
    }

    @Override
    public void onReplyToMessage(String messageId) {
        delegate.onReplyToMessage(messageId);
    }

    @Override
    public void onSources(List<SourceRef> sources) {
        delegate.onSources(sources);
    }

    @Override
    public void onGroupingChunks(List<GroundingChunk> chunks) {
        delegate.onGroupingChunks(chunks);
    }

    protected void onFirstContent() {
    }

    @Override
    public void onComplete() {
        try {
            delegate.onComplete();
        } finally {
            finishOnce(true, null);
        }
    }

    @Override
    public void onError(Throwable error) {
        try {
            delegate.onError(error);
        } finally {
            finishOnce(false, error);
        }
    }

    protected final void finishExternally(boolean success, Throwable error) {
        finishOnce(success, error);
    }

    private void finishOnce(boolean success, Throwable error) {
        if (!finished.compareAndSet(false, true)) {
            return;
        }
        onFinish(success, error);
    }

    protected abstract void onFinish(boolean success, Throwable error);
}

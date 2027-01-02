package com.nageoffer.ai.reagent.infra.chat;

import com.nageoffer.ai.reagent.framework.trace.RagStreamTraceSupport.StreamSpan;

public final class StreamSpanCallback extends ForwardingStreamCallback {
    private final StreamSpan span;

    public StreamSpanCallback(StreamCallback delegate, StreamSpan span) {
        super(delegate);
        this.span = span;
    }

    @Override
    protected void onFinish(boolean success, Throwable error) {
        if (success) {
            span.finishSuccess();
        } else {
            span.finishError(error);
        }
    }

    public void onCancel() {
        span.finishCancelledIfRunning();
        finishExternally(false, null);
    }
}

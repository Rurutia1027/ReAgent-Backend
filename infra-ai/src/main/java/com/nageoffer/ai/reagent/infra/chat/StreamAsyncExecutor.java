package com.nageoffer.ai.reagent.infra.chat;

import com.nageoffer.ai.reagent.infra.http.ModelClientErrorType;
import com.nageoffer.ai.reagent.infra.http.ModelClientException;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import okhttp3.Call;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class StreamAsyncExecutor {
    private static final String STREAM_BUSY_MESSAGE = "Stream Thread Busy!";

    static StreamCancellationHandle submit(Executor executor,
                                           Call call,
                                           StreamCallback callback,
                                           Consumer<AtomicBoolean> streamTask) {
        AtomicBoolean cancelled = new AtomicBoolean(false);
        try {
            CompletableFuture.runAsync(() -> streamTask.accept(cancelled));
        } catch (RejectedExecutionException e) {
            call.cancel();
            callback.onError(new ModelClientException(STREAM_BUSY_MESSAGE,
                    ModelClientErrorType.SERVER_ERROR, null, e));
        }
        return StreamCancellationHandles.fromOkHttp(call, cancelled);
    }
}

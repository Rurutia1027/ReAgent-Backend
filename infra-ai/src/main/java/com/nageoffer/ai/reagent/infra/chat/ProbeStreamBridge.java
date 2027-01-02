//package com.nageoffer.ai.reagent.infra.chat;
//
//import lombok.Getter;
//
//import java.util.concurrent.CompletableFuture;
//
//public class ProbeStreamBridge implements StreamCallback {
//    private final StreamCallback downstream;
//    private final CompletableFuture<ProbeRe>
//
//
//    @Getter
//
//    public static class ProbeResult {
//        enum Type {SUCCESS, ERROR, TIMEOUT, NO_CONTENT}
//
//        ;
//
//        private final Type type;
//        private final Throwable error;
//
//        private ProbeResult(Type type, Throwable error) {
//            this.type = type;
//            this.error = error;
//        }
//
//        static ProbeResult success() {
//            return new ProbeResult(Type.SUCCESS, null);
//        }
//
//        static ProbeResult error(Throwable t) {
//            return new ProbeResult(Type.ERROR, t);
//        }
//
//        static ProbeResult timeout() {
//            return new ProbeResult(Type.TIMEOUT, null);
//        }
//
//        static ProbeResult noContent() {
//            return new ProbeResult(Type.NO_CONTENT, null);
//        }
//
//
//        boolean isSuccess() {
//            return type == Type.SUCCESS;
//        }
//    }
//}

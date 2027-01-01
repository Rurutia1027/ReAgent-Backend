package com.nageoffer.ai.reagent.infra.http;

import lombok.Getter;

@Getter
public class ModelClientException extends RuntimeException {

    private final ModelClientErrorType errorType;

    private final Integer statusCode;

    public ModelClientException(String message, ModelClientErrorType errorType, Integer statusCode, Throwable cause) {
        super(message, cause);
        this.errorType = errorType;
        this.statusCode = statusCode;
    }

    public ModelClientException(String message, ModelClientErrorType errorType, Integer statusCode) {
        super(message);
        this.errorType = errorType;
        this.statusCode = statusCode;
    }

    public static boolean isContentRejected(Throwable e) {
        return e instanceof ModelClientException ex && ex.errorType == ModelClientErrorType.CONTENT_REJECTED;
    }
}

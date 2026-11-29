package com.batchbeam.worker.common.exceptions;

public class ResendInvalidApiKeyException extends RuntimeException {
    public ResendInvalidApiKeyException(String s) {
        super(s);
    }
}

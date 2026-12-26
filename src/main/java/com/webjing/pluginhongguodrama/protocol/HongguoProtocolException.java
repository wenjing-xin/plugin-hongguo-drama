package com.webjing.pluginhongguodrama.protocol;

/**
 * A sanitized failure from the upstream Hongguo protocol.
 *
 * @author webjing
 * @since 1.0.0
 */
public class HongguoProtocolException extends RuntimeException {
    private final int errorCode;
    private final boolean requiresLogin;

    public HongguoProtocolException(String message) {
        this(message, -1, false);
    }

    public HongguoProtocolException(String message, int errorCode, boolean requiresLogin) {
        super(message);
        this.errorCode = errorCode;
        this.requiresLogin = requiresLogin;
    }

    public int getErrorCode() {
        return errorCode;
    }

    public boolean requiresLogin() {
        return requiresLogin;
    }
}

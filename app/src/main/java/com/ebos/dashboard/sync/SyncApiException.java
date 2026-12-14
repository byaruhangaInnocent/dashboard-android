package com.ebos.dashboard.sync;

/** A failed call to the server, classified so the engine can decide what to do next. */
public class SyncApiException extends Exception {

    private static final long serialVersionUID = 1L;

    public enum Kind {
        /** No connectivity, DNS failure, timeout. Never consumes a retry attempt. */
        NETWORK,
        /** Access token rejected and could not be refreshed. User must sign in again. */
        UNAUTHORIZED,
        /** Account, business or device was disabled/removed by the server. */
        ACCOUNT_DISABLED,
        /** Authenticated but not permitted (permission changed). Local data is kept. */
        FORBIDDEN,
        /** HTTP 429. */
        RATE_LIMITED,
        /** HTTP 5xx. */
        SERVER,
        /** The response was not what the protocol allows. */
        PROTOCOL
    }

    private final Kind kind;
    private final int httpStatus;
    private final long retryAfterSeconds;

    public SyncApiException(Kind kind, int httpStatus, long retryAfterSeconds, String message, Throwable cause) {
        super(message, cause);
        this.kind = kind;
        this.httpStatus = httpStatus;
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public SyncApiException(Kind kind, String message) {
        this(kind, 0, 0, message, null);
    }

    public Kind getKind() { return kind; }
    public int getHttpStatus() { return httpStatus; }
    public long getRetryAfterSeconds() { return retryAfterSeconds; }

    public boolean isTransient() {
        return kind == Kind.NETWORK || kind == Kind.RATE_LIMITED || kind == Kind.SERVER;
    }
}

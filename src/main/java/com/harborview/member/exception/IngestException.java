package com.harborview.member.exception;

/**
 * Thrown when file ingest fails due to parsing or processing errors.
 */
public class IngestException extends RuntimeException {

    public IngestException(String message) {
        super(message);
    }

    public IngestException(String message, Throwable cause) {
        super(message, cause);
    }
}

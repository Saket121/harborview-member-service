package com.harborview.member.constant;

/**
 * Outcome status codes returned by the ingest pipeline.
 */
public enum IngestStatus {

    PROCESSED("processed"),
    ALREADY_PROCESSED("already_processed"),
    PARSE_ERROR("parse_error");

    private final String value;

    IngestStatus(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }
}

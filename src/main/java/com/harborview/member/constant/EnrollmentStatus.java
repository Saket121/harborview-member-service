package com.harborview.member.constant;

public enum EnrollmentStatus {

    ACTIVE("active"),
    PENDING("pending"),
    DECEASED("deceased"),
    DISENROLLED("disenrolled");

    private final String value;

    EnrollmentStatus(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }

    public static EnrollmentStatus fromValue(String value) {
        if (value == null) return null;
        for (EnrollmentStatus s : values()) {
            if (s.value.equalsIgnoreCase(value)) return s;
        }
        return null;
    }
}

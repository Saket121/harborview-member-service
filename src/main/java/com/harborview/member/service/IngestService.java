package com.harborview.member.service;

import com.harborview.member.dto.IngestResultDto;

/**
 * Accepts external export files (members, claims) and feeds them into
 * the merge pipeline. All ingest operations are idempotent — replaying
 * the same file content is a safe no-op.
 */
public interface IngestService {

    IngestResultDto ingestMemberPage(Long tenantId, String fileName, String fileContent);
    IngestResultDto ingestClaims(Long tenantId, String fileName, String fileContent);

    static String sha256(String input) {
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(hash);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 not available", e);
        }
    }
}

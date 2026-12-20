package com.harborview.member.controller;

import com.harborview.member.config.TenantContext;
import com.harborview.member.dto.IngestResultDto;
import com.harborview.member.exception.IngestException;
import com.harborview.member.service.IngestService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Accepts export file uploads and delegates to the ingest pipeline.
 */
@RestController
@RequestMapping("/api/v1/ingest")
@RequiredArgsConstructor
public class IngestController {

    private final IngestService ingestService;

    /** Ingest a member export page (JSON). */
    @PostMapping("/members")
    public ResponseEntity<IngestResultDto> ingestMembers(@RequestParam("file") MultipartFile file) {
        Long tenantId = TenantContext.getTenantId();
        String content = extractContent(file);
        String fileName = resolveFileName(file);
        IngestResultDto result = ingestService.ingestMemberPage(tenantId, fileName, content);
        return ResponseEntity.ok(result);
    }

    /** Ingest a claims export (JSON). */
    @PostMapping("/claims")
    public ResponseEntity<IngestResultDto> ingestClaims(@RequestParam("file") MultipartFile file) {
        Long tenantId = TenantContext.getTenantId();
        String content = extractContent(file);
        String fileName = resolveFileName(file);
        IngestResultDto result = ingestService.ingestClaims(tenantId, fileName, content);
        return ResponseEntity.ok(result);
    }

    private String extractContent(MultipartFile file) {
        try {
            return new String(file.getBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IngestException("Failed to read uploaded file", e);
        }
    }

    private String resolveFileName(MultipartFile file) {
        return file.getOriginalFilename() != null ? file.getOriginalFilename() : "unknown.json";
    }
}

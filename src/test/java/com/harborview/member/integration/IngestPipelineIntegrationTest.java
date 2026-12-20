package com.harborview.member.integration;

import com.harborview.member.dto.IngestResultDto;
import com.harborview.member.entity.Tenant;
import com.harborview.member.repository.GoldenRecordRepository;
import com.harborview.member.repository.TenantRepository;
import com.harborview.member.service.IngestService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/**
 * End-to-end integration test: file ingest → merge → golden record store.
 * Uses a dedicated tenant so we don't collide with the DataLoader seed data.
 */
@SpringBootTest
@Transactional
class IngestPipelineIntegrationTest {

    @Autowired private IngestService ingestService;
    @Autowired private GoldenRecordRepository goldenRecordRepo;
    @Autowired private TenantRepository tenantRepo;

    private Long tenantId;

    @BeforeEach
    void setUp() {
        Tenant t = tenantRepo.findByName("test-integration")
                .orElseGet(() -> tenantRepo.save(new Tenant("test-integration")));
        tenantId = t.getId();
    }

    @Test
    @DisplayName("full pipeline: ingest all 5 pages, verify golden record count and idempotent replay")
    void fullIngestPipeline() throws Exception {
        // ingest all 5 pages
        for (int i = 1; i <= 5; i++) {
            String content = loadFile("data/members_page_" + i + ".json");
            IngestResultDto result = ingestService.ingestMemberPage(tenantId, "page" + i + ".json", content);
            assertEquals("processed", result.status());
        }

        long afterFirst = goldenRecordRepo.countByTenantId(tenantId);
        assertTrue(afterFirst > 0, "should have created golden records");

        // replay the same files — idempotent, nothing should change
        for (int i = 1; i <= 5; i++) {
            String content = loadFile("data/members_page_" + i + ".json");
            IngestResultDto result = ingestService.ingestMemberPage(tenantId, "page" + i + ".json", content);
            assertEquals("already_processed", result.status());
        }

        long afterReplay = goldenRecordRepo.countByTenantId(tenantId);
        assertEquals(afterFirst, afterReplay, "replay must not change golden record count");
    }

    @Test
    @DisplayName("claims replay is idempotent")
    void claimsReplay() throws Exception {
        String content = loadFile("data/recent_claims.json");

        IngestResultDto first = ingestService.ingestClaims(tenantId, "claims.json", content);
        assertEquals("processed", first.status());

        IngestResultDto second = ingestService.ingestClaims(tenantId, "claims.json", content);
        assertEquals("already_processed", second.status());
    }

    private String loadFile(String path) throws Exception {
        return new String(new ClassPathResource(path).getInputStream().readAllBytes(), StandardCharsets.UTF_8);
    }
}

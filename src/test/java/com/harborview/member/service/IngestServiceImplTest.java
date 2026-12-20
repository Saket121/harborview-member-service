package com.harborview.member.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.harborview.member.dto.IngestResultDto;
import com.harborview.member.entity.IngestLog;
import com.harborview.member.entity.QuarantineRecord;
import com.harborview.member.repository.ClaimRepository;
import com.harborview.member.repository.IngestLogRepository;
import com.harborview.member.repository.QuarantineRecordRepository;
import com.harborview.member.service.impl.IngestServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IngestServiceImplTest {

    @Mock
    private IngestLogRepository ingestLogRepo;

    @Mock
    private QuarantineRecordRepository quarantineRepo;

    @Mock
    private ClaimRepository claimRepo;

    @Mock
    private MergeService mergeService;

    // Match the app's SNAKE_CASE config — otherwise Jackson can't parse snapshot_date, member_key etc.
    @Spy
    private ObjectMapper objectMapper = new ObjectMapper()
            .setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);

    @InjectMocks
    private IngestServiceImpl ingestService;

    @Captor
    private ArgumentCaptor<IngestLog> logCaptor;

    @Captor
    private ArgumentCaptor<QuarantineRecord> quarantineCaptor;

    private static final Long TENANT = 1L;

    @Test
    @DisplayName("returns already_processed when file hash has been seen before")
    void idempotency_duplicateHash_skips() {
        when(ingestLogRepo.existsByTenantIdAndFileHash(eq(TENANT), anyString())).thenReturn(true);

        IngestResultDto result = ingestService.ingestMemberPage(TENANT, "page1.json", "{\"data\":[]}");

        assertEquals("already_processed", result.status());
        assertEquals(0, result.totalRecords());
        // should never touch the merge service
        verifyNoInteractions(mergeService);
    }

    @Test
    @DisplayName("processes valid member records and logs the ingest")
    void ingestMemberPage_validRecords_processesAll() {
        when(ingestLogRepo.existsByTenantIdAndFileHash(eq(TENANT), anyString())).thenReturn(false);
        when(mergeService.mergeRecord(eq(TENANT), any(), any(LocalDate.class))).thenReturn(true);

        String json = """
                {
                  "snapshot_date": "2026-12-11",
                  "page": 1,
                  "page_size": 25,
                  "total_pages": 1,
                  "data": [
                    {
                      "member_key": "SYN-M-001",
                      "first_name": "Dolores",
                      "last_name": "Quinones",
                      "sex": "F",
                      "birth_year": 1943,
                      "preferred_language": "en",
                      "phone": "(407) 555-0112",
                      "care_manager": "Dube N.",
                      "risk_level": "Low",
                      "open_gaps": ["CBP"],
                      "last_contact_at": "2026-10-22T21:33:00Z",
                      "last_contact_outcome": "reached",
                      "contact_prefs": { "phone": true, "sms": true, "do_not_contact": false },
                      "enrollment_status": "active"
                    }
                  ]
                }
                """;

        IngestResultDto result = ingestService.ingestMemberPage(TENANT, "page1.json", json);

        assertEquals("processed", result.status());
        assertEquals(1, result.totalRecords());
        verify(mergeService, times(1)).mergeRecord(eq(TENANT), any(), eq(LocalDate.of(2026, 12, 11)));

        // verify ingest log was written
        verify(ingestLogRepo).save(logCaptor.capture());
        assertEquals(1, logCaptor.getValue().getTotalRecords());
    }

    @Test
    @DisplayName("quarantines records with missing member_key")
    void ingestMemberPage_missingKey_quarantines() {
        when(ingestLogRepo.existsByTenantIdAndFileHash(eq(TENANT), anyString())).thenReturn(false);

        // member_key is null — should be quarantined
        String json = """
                {
                  "snapshot_date": "2026-12-11",
                  "page": 1, "page_size": 1, "total_pages": 1,
                  "data": [{
                    "first_name": "Ghost",
                    "last_name": "Record",
                    "birth_year": 1980,
                    "enrollment_status": "active"
                  }]
                }
                """;

        IngestResultDto result = ingestService.ingestMemberPage(TENANT, "bad.json", json);

        assertEquals(1, result.quarantinedRecords());
        verify(quarantineRepo).save(quarantineCaptor.capture());
        assertEquals("missing_member_key", quarantineCaptor.getValue().getReason());
        // merge service should NOT be called for quarantined records
        verifyNoInteractions(mergeService);
    }

    @Test
    @DisplayName("quarantines deceased members instead of merging")
    void ingestMemberPage_deceased_quarantines() {
        when(ingestLogRepo.existsByTenantIdAndFileHash(eq(TENANT), anyString())).thenReturn(false);

        String json = """
                {
                  "snapshot_date": "2026-12-11",
                  "page": 1, "page_size": 1, "total_pages": 1,
                  "data": [{
                    "member_key": "SYN-M-999",
                    "first_name": "John",
                    "last_name": "Doe",
                    "birth_year": 1940,
                    "enrollment_status": "deceased"
                  }]
                }
                """;

        IngestResultDto result = ingestService.ingestMemberPage(TENANT, "deceased.json", json);

        assertEquals(1, result.quarantinedRecords());
        verify(quarantineRepo).save(quarantineCaptor.capture());
        assertEquals("deceased_member", quarantineCaptor.getValue().getReason());
    }

    @Test
    @DisplayName("returns parse_error for invalid JSON")
    void ingestMemberPage_badJson_returnsParseError() {
        when(ingestLogRepo.existsByTenantIdAndFileHash(eq(TENANT), anyString())).thenReturn(false);

        IngestResultDto result = ingestService.ingestMemberPage(TENANT, "corrupt.json", "not valid json{{{");

        assertEquals("parse_error", result.status());
        verifyNoInteractions(mergeService);
    }

    @Test
    @DisplayName("claims ingest skips duplicates by content hash")
    void ingestClaims_duplicateHash_skips() {
        when(ingestLogRepo.existsByTenantIdAndFileHash(eq(TENANT), anyString())).thenReturn(false);
        // first claim is new, second is a dupe
        when(claimRepo.existsByTenantIdAndContentHash(eq(TENANT), anyString()))
                .thenReturn(false)
                .thenReturn(true);

        String json = """
                {
                  "data": [
                    { "member_key": "SYN-M-100", "code": "99213", "service_date": "2026-11-01", "received_date": "2026-11-05" },
                    { "member_key": "SYN-M-100", "code": "99213", "service_date": "2026-11-01", "received_date": "2026-11-05" }
                  ]
                }
                """;

        IngestResultDto result = ingestService.ingestClaims(TENANT, "claims.json", json);

        assertEquals("processed", result.status());
        assertEquals(2, result.totalRecords());
        // only one claim actually saved
        verify(claimRepo, times(1)).save(any());
    }

    @Test
    @DisplayName("SHA-256 produces consistent hex digest")
    void sha256_deterministic() {
        String hash1 = IngestService.sha256("hello world");
        String hash2 = IngestService.sha256("hello world");
        assertEquals(hash1, hash2);
        assertEquals(64, hash1.length(), "SHA-256 hex digest is always 64 chars");
    }
}

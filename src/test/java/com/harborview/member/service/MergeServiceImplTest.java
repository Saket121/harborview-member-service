package com.harborview.member.service;

import com.harborview.member.dto.ContactPrefsDto;
import com.harborview.member.dto.MemberRecordDto;
import com.harborview.member.entity.GoldenRecord;
import com.harborview.member.entity.MergeAudit;
import com.harborview.member.mapper.GoldenRecordMapper;
import com.harborview.member.repository.GoldenRecordRepository;
import com.harborview.member.repository.MergeAuditRepository;
import com.harborview.member.service.impl.MergeServiceImpl;
import com.harborview.member.service.impl.NicknameResolverImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MergeServiceImplTest {

    @Mock
    private GoldenRecordRepository goldenRecordRepo;

    @Mock
    private MergeAuditRepository mergeAuditRepo;

    // Real nickname resolver — it's a pure function, no need to mock
    @Spy
    private NicknameResolverImpl nicknameResolver;

    @Mock
    private GoldenRecordMapper mapper;

    @InjectMocks
    private MergeServiceImpl mergeService;

    @Captor
    private ArgumentCaptor<GoldenRecord> goldenCaptor;

    @Captor
    private ArgumentCaptor<MergeAudit> auditCaptor;

    private static final Long TENANT = 1L;
    private static final LocalDate SNAPSHOT = LocalDate.of(2026, 12, 11);

    @BeforeEach
    void setUp() {
        // mapper.toJson and parseJsonList get called a lot — wire up sensible defaults
        lenient().when(mapper.toJson(anyList())).thenAnswer(inv -> {
            List<String> list = inv.getArgument(0);
            return "[\"" + String.join("\",\"", list) + "\"]";
        });
        lenient().when(mapper.parseJsonList(anyString())).thenAnswer(inv -> {
            String json = inv.getArgument(0);
            if (json == null || json.equals("[]")) return List.of();
            // quick-and-dirty parse for test purposes
            return List.of(json.replaceAll("[\\[\\]\"]", "").split(","));
        });
        lenient().when(mapper.parseJsonList(isNull())).thenReturn(List.of());
    }

    // ---- new record creation ----

    @Test
    @DisplayName("creates a new golden record when no match exists")
    void mergeRecord_noMatch_createsNew() {
        // no existing records for this tenant
        when(goldenRecordRepo.findByTenantIdAndMemberKeysContaining(eq(TENANT), anyString()))
                .thenReturn(Collections.emptyList());
        when(goldenRecordRepo.findByTenantId(TENANT)).thenReturn(Collections.emptyList());

        MemberRecordDto incoming = buildMember("SYN-M-100", "Carlos", "Rivera", 1958);
        boolean created = mergeService.mergeRecord(TENANT, incoming, SNAPSHOT);

        assertTrue(created);
        verify(goldenRecordRepo).save(goldenCaptor.capture());
        GoldenRecord saved = goldenCaptor.getValue();
        assertEquals("Carlos", saved.getFirstName());
        assertEquals("Rivera", saved.getLastName());
        assertEquals(TENANT, saved.getTenantId());
        assertNotNull(saved.getGoldenId(), "golden ID should be assigned");
    }

    // ---- exact key match ----

    @Test
    @DisplayName("merges into existing record on exact member_key match")
    void mergeRecord_exactKeyMatch_mergesIntoExisting() {
        GoldenRecord existing = existingGolden("SYN-M-200", "Maria", "Santos",
                Instant.parse("2026-10-01T00:00:00Z"));

        when(goldenRecordRepo.findByTenantIdAndMemberKeysContaining(TENANT, "SYN-M-200"))
                .thenReturn(List.of(existing));
        when(mapper.parseJsonList("[\"SYN-M-200\"]")).thenReturn(List.of("SYN-M-200"));

        // incoming has a later timestamp, should win
        MemberRecordDto incoming = buildMemberWithTimestamp("SYN-M-200", "Maria", "Santos",
                1965, "2026-11-15T10:00:00Z");
        boolean created = mergeService.mergeRecord(TENANT, incoming, SNAPSHOT);

        assertFalse(created, "should merge, not create");
        verify(goldenRecordRepo).save(any(GoldenRecord.class));
        verify(mergeAuditRepo).save(auditCaptor.capture());
        assertEquals("exact_key_match", auditCaptor.getValue().getMergeReason());
    }

    // ---- fuzzy match ----

    @Test
    @DisplayName("fuzzy-matches Bill to William when last name + birth year also match")
    void mergeRecord_fuzzyMatch_nicknameVariant() {
        GoldenRecord existing = existingGolden("SYN-M-300", "William", "Underhill",
                Instant.parse("2026-10-15T00:00:00Z"));
        existing.setBirthYear(1969);

        // no exact key match
        when(goldenRecordRepo.findByTenantIdAndMemberKeysContaining(eq(TENANT), eq("SYN-M-301")))
                .thenReturn(Collections.emptyList());
        // but fuzzy scan finds the existing record
        when(goldenRecordRepo.findByTenantId(TENANT)).thenReturn(List.of(existing));

        MemberRecordDto bill = buildMember("SYN-M-301", "Bill", "Underhill", 1969);
        boolean created = mergeService.mergeRecord(TENANT, bill, SNAPSHOT);

        assertFalse(created, "Bill should merge into William's record");
        verify(mergeAuditRepo).save(auditCaptor.capture());
        assertTrue(auditCaptor.getValue().getMergeReason().contains("fuzzy_match"));
    }

    @Test
    @DisplayName("does NOT fuzzy-match when birth years differ")
    void mergeRecord_fuzzyMatch_birthYearMismatch_noMerge() {
        GoldenRecord existing = existingGolden("SYN-M-400", "William", "Underhill",
                Instant.parse("2026-10-15T00:00:00Z"));
        existing.setBirthYear(1969);

        when(goldenRecordRepo.findByTenantIdAndMemberKeysContaining(eq(TENANT), eq("SYN-M-401")))
                .thenReturn(Collections.emptyList());
        when(goldenRecordRepo.findByTenantId(TENANT)).thenReturn(List.of(existing));

        // same name variant but different birth year — should NOT merge
        MemberRecordDto bill = buildMember("SYN-M-401", "Bill", "Underhill", 1975);
        boolean created = mergeService.mergeRecord(TENANT, bill, SNAPSHOT);

        assertTrue(created, "different birth year = different person, conservative match");
    }

    // ---- timestamp and conflict resolution ----

    @Nested
    @DisplayName("Timestamp handling")
    class TimestampTests {

        @Test
        void parsesUTC() {
            Instant ts = mergeService.parseTimestamp("2026-10-15T23:36:00Z");
            assertNotNull(ts);
        }

        @Test
        void normalisesOffsetToUTC() {
            Instant eastern = mergeService.parseTimestamp("2026-10-28T18:00:00-05:00");
            Instant utc = mergeService.parseTimestamp("2026-10-28T23:00:00Z");
            assertEquals(utc, eastern, "EST offset should convert to same UTC instant");
        }

        @Test
        void returnsNullForGarbage() {
            assertNull(mergeService.parseTimestamp(null));
            assertNull(mergeService.parseTimestamp(""));
            assertNull(mergeService.parseTimestamp("not-a-date"));
        }

        @Test
        void detectsFutureDatedTimestamps() {
            Instant future = Instant.parse("2026-12-19T06:00:00Z");
            assertTrue(mergeService.isFutureDated(future, SNAPSHOT));
        }

        @Test
        void timestampOnSnapshotDayIsNotSuspect() {
            Instant sameDay = Instant.parse("2026-12-11T23:59:00Z");
            assertFalse(mergeService.isFutureDated(sameDay, SNAPSHOT));
        }
    }

    @Nested
    @DisplayName("Conflict resolution — incoming wins?")
    class ConflictTests {

        @Test
        void laterTimestamp_wins() {
            Instant old = Instant.parse("2026-10-01T00:00:00Z");
            Instant newer = Instant.parse("2026-11-01T00:00:00Z");
            assertTrue(mergeService.shouldIncomingWin(old, newer, false));
        }

        @Test
        void suspectTimestamp_neverWins() {
            Instant old = Instant.parse("2026-10-01T00:00:00Z");
            Instant suspect = Instant.parse("2026-12-25T00:00:00Z");
            assertFalse(mergeService.shouldIncomingWin(old, suspect, true));
        }

        @Test
        void nullIncoming_loses() {
            Instant existing = Instant.parse("2026-10-01T00:00:00Z");
            assertFalse(mergeService.shouldIncomingWin(existing, null, false));
        }

        @Test
        void nullExisting_incomingWins() {
            Instant incoming = Instant.parse("2026-10-01T00:00:00Z");
            assertTrue(mergeService.shouldIncomingWin(null, incoming, false));
        }
    }

    // ---- priority scoring ----

    @Nested
    @DisplayName("Priority scoring")
    class PriorityTests {

        @Test
        void veryHigh_threeGaps_neverContacted() {
            GoldenRecord gr = new GoldenRecord();
            gr.setRiskLevel("Very High");
            gr.setOpenGaps("[\"CBP\",\"BCS-E\",\"COL-E\"]");
            gr.setLastContactAt(null);

            when(mapper.parseJsonList("[\"CBP\",\"BCS-E\",\"COL-E\"]"))
                    .thenReturn(List.of("CBP", "BCS-E", "COL-E"));

            // 4*100 + 3*25 + 50 (never contacted bonus) = 525
            assertEquals(525, mergeService.calculatePriority(gr));
        }

        @Test
        void low_oneGap_recentContact() {
            GoldenRecord gr = new GoldenRecord();
            gr.setRiskLevel("Low");
            gr.setOpenGaps("[\"CBP\"]");
            gr.setLastContactAt(Instant.now()); // just contacted

            when(mapper.parseJsonList("[\"CBP\"]")).thenReturn(List.of("CBP"));

            // 1*100 + 1*25 + 0 (recent) = 125
            assertEquals(125, mergeService.calculatePriority(gr));
        }
    }

    // ---- helpers ----

    private MemberRecordDto buildMember(String key, String first, String last, int birthYear) {
        return new MemberRecordDto(key, first, last, "F", birthYear,
                "en", "(407) 555-0100", "Dube N.", "High",
                List.of("CBP"), "2026-10-15T23:36:00Z", "reached",
                new ContactPrefsDto(true, false, false), "active");
    }

    private MemberRecordDto buildMemberWithTimestamp(String key, String first, String last,
                                                     int birthYear, String ts) {
        return new MemberRecordDto(key, first, last, "F", birthYear,
                "en", "(407) 555-0100", "Dube N.", "High",
                List.of("CBP"), ts, "reached",
                new ContactPrefsDto(true, false, false), "active");
    }

    private GoldenRecord existingGolden(String memberKey, String first, String last, Instant lastContact) {
        GoldenRecord gr = new GoldenRecord();
        gr.setTenantId(TENANT);
        gr.setGoldenId("golden-" + memberKey);
        gr.setMemberKeys("[\"" + memberKey + "\"]");
        gr.setFirstName(first);
        gr.setLastName(last);
        gr.setBirthYear(1965);
        gr.setLastContactAt(lastContact);
        gr.setCareManager("Dube N.");
        gr.setRiskLevel("High");
        gr.setOpenGaps("[\"CBP\"]");
        gr.setContactPhone(true);
        gr.setContactSms(false);
        gr.setDoNotContact(false);
        gr.setEnrollmentStatus("active");
        return gr;
    }
}

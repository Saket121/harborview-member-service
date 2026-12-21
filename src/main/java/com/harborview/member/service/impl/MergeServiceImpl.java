package com.harborview.member.service.impl;

import com.harborview.member.constant.GapDeadline;
import com.harborview.member.constant.RiskLevel;
import com.harborview.member.dto.MemberRecordDto;
import com.harborview.member.entity.GoldenRecord;
import com.harborview.member.entity.MergeAudit;
import com.harborview.member.mapper.GoldenRecordMapper;
import com.harborview.member.repository.GoldenRecordRepository;
import com.harborview.member.repository.MergeAuditRepository;
import com.harborview.member.service.MergeService;
import com.harborview.member.service.NicknameResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.*;
import java.time.format.DateTimeParseException;
import java.util.*;

/**
 * <p>Resolution strategy:
 * <ol>
 *   <li>Phase 1 — exact {@code member_key} match against the golden store.</li>
 *   <li>Phase 2 — fuzzy demographic match (normalised first-name + last-name + birth-year).</li>
 *   <li>Conflict winner determined by {@code last_contact_at} event time (UTC).
 *       Future-dated timestamps (after snapshot_date + 1 day) are flagged suspect and never win.</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MergeServiceImpl implements MergeService {

    private final GoldenRecordRepository goldenRecordRepo;
    private final MergeAuditRepository mergeAuditRepo;
    private final NicknameResolver nicknameResolver;
    private final GoldenRecordMapper mapper;

    @Override
    public boolean mergeRecord(Long tenantId, MemberRecordDto incoming, LocalDate snapshotDate) {
        // Phase 1: exact member_key match
        GoldenRecord existing = findByMemberKey(tenantId, incoming.memberKey());
        if (existing != null) {
            mergeIntoExisting(existing, incoming, snapshotDate, "exact_key_match");
            return false;
        }

        // Phase 2: fuzzy demographic match
        // Conservative: requires all three of (normalised first name, last name, birth year).
        // Colleen was clear — false merge is worse than leaving a dup.
        existing = findFuzzyMatch(tenantId, incoming);
        if (existing != null) {
            addMemberKeyToGolden(existing, incoming.memberKey());
            String reason = String.format("fuzzy_match: normalized_name=%s, last_name=%s, birth_year=%s",
                    nicknameResolver.normalize(incoming.firstName()),
                    incoming.lastName(),
                    incoming.birthYear());
            mergeIntoExisting(existing, incoming, snapshotDate, reason);
            return false;
        }

        // No match — create new golden record
        createNewGoldenRecord(tenantId, incoming, snapshotDate);
        return true;
    }

    // ---- key-based lookup ----

    private GoldenRecord findByMemberKey(Long tenantId, String memberKey) {
        // LIKE-based search can overmatch (e.g. "SYN-M-10" matches "SYN-M-100"),
        // so we verify exact containment in the parsed JSON array
        List<GoldenRecord> candidates = goldenRecordRepo
                .findByTenantIdAndMemberKeysContaining(tenantId, memberKey);

        for (GoldenRecord gr : candidates) {
            List<String> keys = mapper.parseJsonList(gr.getMemberKeys());
            if (keys.contains(memberKey)) {
                return gr;
            }
        }
        return null;
    }

    // ---- fuzzy match ----

    // TODO: at 5M members this full-table scan won't fly — need a normalised_name
    // index column or a dedicated matching table. Fine for 108K.
    private GoldenRecord findFuzzyMatch(Long tenantId, MemberRecordDto incoming) {
        if (incoming.firstName() == null || incoming.lastName() == null || incoming.birthYear() == null) {
            return null;
        }

        String normalizedName = nicknameResolver.normalize(incoming.firstName());
        List<GoldenRecord> allRecords = goldenRecordRepo.findByTenantId(tenantId);

        for (GoldenRecord gr : allRecords) {
            if (gr.getLastName() != null
                    && gr.getLastName().equalsIgnoreCase(incoming.lastName())
                    && gr.getBirthYear() != null
                    && gr.getBirthYear().equals(incoming.birthYear())
                    && nicknameResolver.normalize(gr.getFirstName()).equals(normalizedName)) {
                log.info("Fuzzy match found: incoming record merged with existing golden_id={}",
                        gr.getGoldenId());
                return gr;
            }
        }
        return null;
    }

    // ---- merge operations ----

    private void mergeIntoExisting(GoldenRecord existing, MemberRecordDto incoming,
                                   LocalDate snapshotDate, String reason) {
        Instant incomingTs = parseTimestamp(incoming.lastContactAt());
        Instant existingTs = existing.getLastContactAt();
        boolean isSuspect = isFutureDated(incomingTs, snapshotDate);

        List<String> changes = new ArrayList<>();
        boolean incomingWins = shouldIncomingWin(existingTs, incomingTs, isSuspect);

        if (incomingWins) {
            if (!Objects.equals(existing.getFirstName(), incoming.firstName())) {
                changes.add("first_name");
            }
            existing.setFirstName(incoming.firstName());
            existing.setLastName(incoming.lastName());
            existing.setSex(incoming.sex());
            existing.setPreferredLanguage(incoming.preferredLanguage());
            existing.setPhone(incoming.phone());
            existing.setCareManager(incoming.careManager());
            existing.setRiskLevel(incoming.riskLevel());
            existing.setLastContactAt(incomingTs);
            existing.setLastContactSuspect(isSuspect);
            existing.setLastContactOutcome(incoming.lastContactOutcome());

            if (incoming.contactPrefs() != null) {
                existing.setContactPhone(incoming.contactPrefs().phone());
                existing.setContactSms(incoming.contactPrefs().sms());
                existing.setDoNotContact(incoming.contactPrefs().doNotContact());
            }
            existing.setEnrollmentStatus(incoming.enrollmentStatus());
        }

        if (incomingWins && incoming.openGaps() != null) {
            existing.setOpenGaps(mapper.toJson(incoming.openGaps()));
        }

        existing.setSnapshotDate(snapshotDate);
        existing.setPriorityScore(calculatePriority(existing));
        existing.setUrgentGap(GapDeadline.hasUrgentGap(
                mapper.parseJsonList(existing.getOpenGaps()), LocalDate.now()));
        goldenRecordRepo.save(existing);

        // Audit trail
        MergeAudit audit = new MergeAudit();
        audit.setTenantId(existing.getTenantId());
        audit.setGoldenId(existing.getGoldenId());
        audit.setSourceKey(incoming.memberKey());
        audit.setTargetKey(mapper.parseJsonList(existing.getMemberKeys()).get(0));
        audit.setMergeReason(reason);
        audit.setFieldChanges(String.join(",", changes));
        mergeAuditRepo.save(audit);
    }

    private void createNewGoldenRecord(Long tenantId, MemberRecordDto incoming, LocalDate snapshotDate) {
        GoldenRecord gr = new GoldenRecord();
        gr.setTenantId(tenantId);
        gr.setGoldenId(UUID.randomUUID().toString());
        gr.setMemberKeys(mapper.toJson(List.of(incoming.memberKey())));
        gr.setFirstName(incoming.firstName());
        gr.setLastName(incoming.lastName());
        gr.setSex(incoming.sex());
        gr.setBirthYear(incoming.birthYear());
        gr.setPreferredLanguage(incoming.preferredLanguage());
        gr.setPhone(incoming.phone());
        gr.setCareManager(incoming.careManager());
        gr.setRiskLevel(incoming.riskLevel());
        gr.setOpenGaps(incoming.openGaps() != null ? mapper.toJson(incoming.openGaps()) : "[]");

        Instant ts = parseTimestamp(incoming.lastContactAt());
        gr.setLastContactAt(ts);
        gr.setLastContactSuspect(isFutureDated(ts, snapshotDate));
        gr.setLastContactOutcome(incoming.lastContactOutcome());

        if (incoming.contactPrefs() != null) {
            gr.setContactPhone(incoming.contactPrefs().phone());
            gr.setContactSms(incoming.contactPrefs().sms());
            gr.setDoNotContact(incoming.contactPrefs().doNotContact());
        } else {
            gr.setContactPhone(false);
            gr.setContactSms(false);
            gr.setDoNotContact(false);
        }

        gr.setEnrollmentStatus(incoming.enrollmentStatus());
        gr.setSnapshotDate(snapshotDate);
        gr.setPriorityScore(calculatePriority(gr));
        gr.setUrgentGap(GapDeadline.hasUrgentGap(
                incoming.openGaps() != null ? incoming.openGaps() : List.of(), LocalDate.now()));
        goldenRecordRepo.save(gr);
    }

    private void addMemberKeyToGolden(GoldenRecord gr, String newKey) {
        List<String> keys = new ArrayList<>(mapper.parseJsonList(gr.getMemberKeys()));
        if (!keys.contains(newKey)) {
            keys.add(newKey);
            gr.setMemberKeys(mapper.toJson(keys));
        }
    }

    // ---- timestamp utilities ----

    @Override
    public Instant parseTimestamp(String ts) {
        if (ts == null || ts.isBlank()) return null;
        try {
            return OffsetDateTime.parse(ts).toInstant();
        } catch (DateTimeParseException e) {
            log.warn("Unparseable timestamp: [REDACTED]");
            return null;
        }
    }

    @Override
    public boolean isFutureDated(Instant ts, LocalDate snapshotDate) {
        if (ts == null || snapshotDate == null) return false;
        // snapshot_date end-of-day + 1 day buffer for timezone edge cases
        Instant cutoff = snapshotDate.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        return ts.isAfter(cutoff);
    }

    @Override
    public boolean shouldIncomingWin(Instant existingTs, Instant incomingTs, boolean incomingSuspect) {
        if (incomingSuspect) return false;
        if (incomingTs == null) return false;
        if (existingTs == null) return true;
        return incomingTs.isAfter(existingTs);
    }

    // ---- priority scoring ----

    @Override
    public int calculatePriority(GoldenRecord gr) {
        int riskWeight = RiskLevel.weightOf(gr.getRiskLevel());
        int gapCount = mapper.parseJsonList(gr.getOpenGaps()).size();
        int recencyBonus = calculateRecencyBonus(gr.getLastContactAt());

        return riskWeight * 100 + gapCount * 25 + recencyBonus;
    }

    private int calculateRecencyBonus(Instant lastContactAt) {
        if (lastContactAt == null) return 50;
        long daysSinceContact = Duration.between(lastContactAt, Instant.now()).toDays();
        if (daysSinceContact > 60) return 30;
        if (daysSinceContact > 30) return 15;
        return 0;
    }

    // ---- JSON helpers (delegated to mapper) ----

    @Override
    public List<String> parseJsonList(String json) {
        return mapper.parseJsonList(json);
    }

    @Override
    public String toJson(List<String> list) {
        return mapper.toJson(list);
    }

    @Override
    public void recomputeUrgentGaps(Long tenantId) {
        LocalDate today = LocalDate.now();
        List<GoldenRecord> all = goldenRecordRepo.findByTenantId(tenantId);
        int updated = 0;
        for (GoldenRecord gr : all) {
            boolean urgent = GapDeadline.hasUrgentGap(mapper.parseJsonList(gr.getOpenGaps()), today);
            if (!Boolean.valueOf(urgent).equals(gr.getUrgentGap())) {
                gr.setUrgentGap(urgent);
                goldenRecordRepo.save(gr);
                updated++;
            }
        }
        log.info("Recomputed urgent_gap flags for tenant {}: {} records updated", tenantId, updated);
    }
}

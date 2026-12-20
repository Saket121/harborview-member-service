package com.harborview.member.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.harborview.member.constant.EnrollmentStatus;
import com.harborview.member.constant.IngestStatus;
import com.harborview.member.dto.*;
import com.harborview.member.entity.Claim;
import com.harborview.member.entity.IngestLog;
import com.harborview.member.entity.QuarantineRecord;
import com.harborview.member.repository.ClaimRepository;
import com.harborview.member.repository.IngestLogRepository;
import com.harborview.member.repository.QuarantineRecordRepository;
import com.harborview.member.service.IngestService;
import com.harborview.member.service.MergeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class IngestServiceImpl implements IngestService {

    private final IngestLogRepository ingestLogRepo;
    private final QuarantineRecordRepository quarantineRepo;
    private final ClaimRepository claimRepo;
    private final MergeService mergeService;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public IngestResultDto ingestMemberPage(Long tenantId, String fileName, String fileContent) {
        String fileHash = IngestService.sha256(fileContent);

        if (ingestLogRepo.existsByTenantIdAndFileHash(tenantId, fileHash)) {
            log.info("File already ingested, skipping. fileName={}, hash={}", fileName, fileHash);
            return new IngestResultDto(IngestStatus.ALREADY_PROCESSED.getValue(),
                    fileName, 0, 0, 0, fileHash);
        }

        MemberExportPage page;
        try {
            page = objectMapper.readValue(fileContent, MemberExportPage.class);
        } catch (Exception e) {
            log.error("Failed to parse member export file: fileName={}", fileName);
            return new IngestResultDto(IngestStatus.PARSE_ERROR.getValue(),
                    fileName, 0, 0, 0, fileHash);
        }

        LocalDate snapshotDate = page.snapshotDate() != null
                ? LocalDate.parse(page.snapshotDate()) : LocalDate.now();
        List<MemberRecordDto> records = page.data() != null ? page.data() : List.of();

        int merged = 0;
        int quarantined = 0;

        for (MemberRecordDto record : records) {
            String validationError = validateRecord(record);
            if (validationError != null) {
                quarantine(tenantId, record.memberKey(), validationError, record);
                quarantined++;
                continue;
            }

            try {
                boolean isNew = mergeService.mergeRecord(tenantId, record, snapshotDate);
                if (!isNew) merged++;
            } catch (Exception e) {
                log.error("Error merging record. Quarantining. reason={}", e.getMessage());
                quarantine(tenantId, record.memberKey(),
                        "merge_error: " + e.getMessage(), record);
                quarantined++;
            }
        }

        IngestLog ingestLog = new IngestLog();
        ingestLog.setTenantId(tenantId);
        ingestLog.setFileHash(fileHash);
        ingestLog.setFileName(fileName);
        ingestLog.setSnapshotDate(snapshotDate);
        ingestLog.setTotalRecords(records.size());
        ingestLog.setMergedRecords(merged);
        ingestLog.setQuarantinedRecords(quarantined);
        ingestLogRepo.save(ingestLog);

        log.info("Ingest complete: file={}, total={}, merged={}, quarantined={}",
                fileName, records.size(), merged, quarantined);

        return new IngestResultDto(IngestStatus.PROCESSED.getValue(),
                fileName, records.size(), merged, quarantined, fileHash);
    }

    @Override
    @Transactional
    public IngestResultDto ingestClaims(Long tenantId, String fileName, String fileContent) {
        String fileHash = IngestService.sha256(fileContent);

        if (ingestLogRepo.existsByTenantIdAndFileHash(tenantId, fileHash)) {
            log.info("Claims file already ingested, skipping. fileName={}", fileName);
            return new IngestResultDto(IngestStatus.ALREADY_PROCESSED.getValue(),
                    fileName, 0, 0, 0, fileHash);
        }

        ClaimsExport export;
        try {
            export = objectMapper.readValue(fileContent, ClaimsExport.class);
        } catch (Exception e) {
            log.error("Failed to parse claims file: fileName={}", fileName);
            return new IngestResultDto(IngestStatus.PARSE_ERROR.getValue(),
                    fileName, 0, 0, 0, fileHash);
        }

        List<ClaimRecordDto> records = export.data() != null ? export.data() : List.of();
        int inserted = 0;
        int skipped = 0;

        for (ClaimRecordDto record : records) {
            String claimHash = IngestService.sha256(
                    record.memberKey() + record.code()
                    + record.serviceDate() + record.receivedDate());

            if (claimRepo.existsByTenantIdAndContentHash(tenantId, claimHash)) {
                skipped++;
                continue;
            }

            Claim claim = new Claim();
            claim.setTenantId(tenantId);
            claim.setMemberKey(record.memberKey());
            claim.setCode(record.code());
            claim.setServiceDate(record.serviceDate() != null ? LocalDate.parse(record.serviceDate()) : null);
            claim.setReceivedDate(record.receivedDate() != null ? LocalDate.parse(record.receivedDate()) : null);
            claim.setNote(record.note());
            claim.setContentHash(claimHash);
            claimRepo.save(claim);
            inserted++;
        }

        IngestLog ingestLog = new IngestLog();
        ingestLog.setTenantId(tenantId);
        ingestLog.setFileHash(fileHash);
        ingestLog.setFileName(fileName);
        ingestLog.setTotalRecords(records.size());
        ingestLog.setMergedRecords(skipped);
        ingestLog.setQuarantinedRecords(0);
        ingestLogRepo.save(ingestLog);

        log.info("Claims ingest complete: file={}, inserted={}, skipped={}", fileName, inserted, skipped);

        return new IngestResultDto(IngestStatus.PROCESSED.getValue(),
                fileName, records.size(), skipped, 0, fileHash);
    }

    // ---- validation ----

    private String validateRecord(MemberRecordDto record) {
        if (record.memberKey() == null || record.memberKey().isBlank()) {
            return "missing_member_key";
        }
        if (record.lastName() == null || record.lastName().isBlank()) {
            return "missing_last_name";
        }
        if (record.birthYear() == null) {
            return "missing_birth_year";
        }
        // deceased members shouldn't enter the golden record pipeline at all
        if (EnrollmentStatus.DECEASED.getValue().equals(record.enrollmentStatus())) {
            return "deceased_member";
        }
        // TODO: consider validating phone format here (saw "N/A", "000-000-0000" in data)
        // but Colleen said care managers still need the record, so not quarantine-worthy
        return null;
    }

    private void quarantine(Long tenantId, String memberKey,
                            String reason, MemberRecordDto record) {
        QuarantineRecord qr = new QuarantineRecord();
        qr.setTenantId(tenantId);
        qr.setMemberKey(memberKey != null ? memberKey : "UNKNOWN");
        qr.setReason(reason);
        qr.setRawData("record_key=" + (memberKey != null ? memberKey : "null")
                + ", fields_present=" + countPresentFields(record));
        quarantineRepo.save(qr);
    }

    private int countPresentFields(MemberRecordDto record) {
        int count = 0;
        if (record.memberKey() != null) count++;
        if (record.firstName() != null) count++;
        if (record.lastName() != null) count++;
        if (record.birthYear() != null) count++;
        if (record.phone() != null) count++;
        if (record.careManager() != null) count++;
        return count;
    }
}

package com.harborview.member.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Holds records that failed validation during ingest.
 * Stores only non-PHI metadata (member_key + reason code).
 */
@Entity
@Table(name = "quarantine_records", indexes = {
    @Index(name = "idx_quarantine_tenant", columnList = "tenant_id")
})
@Getter
@Setter
@NoArgsConstructor
public class QuarantineRecord extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "ingest_log_id")
    private Long ingestLogId;

    @Column(name = "member_key", length = 20)
    private String memberKey;

    @Column(name = "reason", length = 500)
    private String reason;

    /** Non-PHI summary (e.g. "record_key=SYN-M-005, fields_present=4"). */
    @Column(name = "raw_data", length = 2000)
    private String rawData;
}

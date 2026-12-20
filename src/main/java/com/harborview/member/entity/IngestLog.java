package com.harborview.member.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

/**
 * Audit record for each file ingest operation.
 * The {@code file_hash} column enables SHA-256-based idempotency checks.
 */
@Entity
@Table(name = "ingest_log", indexes = {
    @Index(name = "idx_ingest_tenant_hash", columnList = "tenant_id, file_hash")
})
@Getter
@Setter
@NoArgsConstructor
public class IngestLog extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "file_hash", nullable = false, length = 64)
    private String fileHash;

    @Column(name = "file_name", length = 200)
    private String fileName;

    @Column(name = "snapshot_date")
    private LocalDate snapshotDate;

    @Column(name = "total_records")
    private Integer totalRecords;

    @Column(name = "merged_records")
    private Integer mergedRecords;

    @Column(name = "quarantined_records")
    private Integer quarantinedRecords;
}

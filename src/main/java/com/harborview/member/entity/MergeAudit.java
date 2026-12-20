package com.harborview.member.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Audit trail entry for each merge operation.
 * Records which records were merged and why, without storing PHI.
 */
@Entity
@Table(name = "merge_audit", indexes = {
    @Index(name = "idx_merge_tenant", columnList = "tenant_id")
})
@Getter
@Setter
@NoArgsConstructor
public class MergeAudit extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "golden_id", length = 36)
    private String goldenId;

    @Column(name = "source_key", length = 20)
    private String sourceKey;

    @Column(name = "target_key", length = 20)
    private String targetKey;

    @Column(name = "merge_reason", length = 200)
    private String mergeReason;

    @Column(name = "field_changes", length = 1000)
    private String fieldChanges;
}

package com.harborview.member.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

/**
 * A claims record linked to a member via {@code member_key}.
 * Content-hash deduplication prevents duplicate claim ingestion.
 */
@Entity
@Table(name = "claims", indexes = {
    @Index(name = "idx_claim_tenant_member", columnList = "tenant_id, member_key")
})
@Getter
@Setter
@NoArgsConstructor
public class Claim extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "member_key", nullable = false, length = 20)
    private String memberKey;

    @Column(name = "code", length = 20)
    private String code;

    @Column(name = "service_date")
    private LocalDate serviceDate;

    @Column(name = "received_date")
    private LocalDate receivedDate;

    @Column(name = "note", length = 200)
    private String note;

    @Column(name = "content_hash", length = 64)
    private String contentHash;
}

package com.harborview.member.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;

/**
 * The authoritative "golden" member record produced by the merge pipeline.
 * Each golden record may aggregate one or more source {@code member_key} values
 * when duplicates are detected via exact-key or fuzzy-name matching.
 */
@Entity
@Table(name = "golden_records", indexes = {
    @Index(name = "idx_gr_tenant", columnList = "tenant_id"),
    @Index(name = "idx_gr_golden_id", columnList = "golden_id"),
    @Index(name = "idx_gr_care_manager", columnList = "tenant_id, care_manager"),
    @Index(name = "idx_gr_priority", columnList = "tenant_id, priority_score")
})
@Getter
@Setter
@NoArgsConstructor
public class GoldenRecord extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "golden_id", nullable = false, unique = true, length = 36)
    private String goldenId;

    /** JSON array of all source member_key values merged into this record. */
    @Column(name = "member_keys", nullable = false, length = 500)
    private String memberKeys;

    @Column(name = "first_name", length = 100)
    private String firstName;

    @Column(name = "last_name", length = 100)
    private String lastName;

    @Column(name = "sex", length = 1)
    private String sex;

    @Column(name = "birth_year")
    private Integer birthYear;

    @Column(name = "preferred_language", length = 10)
    private String preferredLanguage;

    @Column(name = "phone", length = 30)
    private String phone;

    @Column(name = "care_manager", length = 100)
    private String careManager;

    @Column(name = "risk_level", length = 20)
    private String riskLevel;

    /** JSON array of open care-gap identifiers (e.g. ["CBP","BCS-E"]). */
    @Column(name = "open_gaps", length = 200)
    private String openGaps;

    @Column(name = "last_contact_at")
    private Instant lastContactAt;

    /** True when {@code last_contact_at} is after the snapshot date — suspect value. */
    @Column(name = "last_contact_suspect")
    private Boolean lastContactSuspect;

    @Column(name = "last_contact_outcome", length = 50)
    private String lastContactOutcome;

    @Column(name = "contact_phone")
    private Boolean contactPhone;

    @Column(name = "contact_sms")
    private Boolean contactSms;

    @Column(name = "do_not_contact")
    private Boolean doNotContact;

    @Column(name = "enrollment_status", length = 20)
    private String enrollmentStatus;

    @Column(name = "snapshot_date")
    private LocalDate snapshotDate;

    /** Computed priority score for worklist ordering. */
    @Column(name = "priority_score")
    private Integer priorityScore;

    /** True when this member has at least one gap closing within 30 days of measure year end. */
    @Column(name = "urgent_gap")
    private Boolean urgentGap;
}

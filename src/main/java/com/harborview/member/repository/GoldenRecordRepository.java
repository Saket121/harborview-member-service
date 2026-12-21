package com.harborview.member.repository;

import com.harborview.member.entity.GoldenRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface GoldenRecordRepository extends JpaRepository<GoldenRecord, Long> {

    Optional<GoldenRecord> findByTenantIdAndGoldenId(Long tenantId, String goldenId);

    List<GoldenRecord> findByTenantIdAndMemberKeysContaining(Long tenantId, String memberKey);

    long countByTenantId(Long tenantId);

    // Worklist filters: active enrollment, not do-not-contact, has at least one open gap.
    // Sorted by priority score descending so the most urgent members surface first.
    @Query("SELECT g FROM GoldenRecord g WHERE g.tenantId = :tenantId "
         + "AND g.doNotContact = false "
         + "AND g.enrollmentStatus = 'active' "
         + "AND g.careManager = :careManager "
         + "AND g.openGaps IS NOT NULL AND g.openGaps <> '[]' "
         + "ORDER BY g.priorityScore DESC")
    Page<GoldenRecord> findWorklist(
        @Param("tenantId") Long tenantId,
        @Param("careManager") String careManager,
        Pageable pageable);

    @Query("SELECT g FROM GoldenRecord g WHERE g.tenantId = :tenantId "
         + "AND (:careManager IS NULL OR g.careManager = :careManager) "
         + "AND (:language IS NULL OR g.preferredLanguage = :language) "
         + "AND (:gap IS NULL OR g.openGaps LIKE CONCAT('%', :gap, '%'))")
    Page<GoldenRecord> search(
        @Param("tenantId") Long tenantId,
        @Param("careManager") String careManager,
        @Param("language") String language,
        @Param("gap") String gap,
        Pageable pageable);

    List<GoldenRecord> findByTenantId(Long tenantId);

    // Today's 20: urgent gap members first (tier), then by priority score within each tier.
    // Same filters as the regular worklist.
    @Query("SELECT g FROM GoldenRecord g WHERE g.tenantId = :tenantId "
         + "AND g.doNotContact = false "
         + "AND g.enrollmentStatus = 'active' "
         + "AND g.careManager = :careManager "
         + "AND g.openGaps IS NOT NULL AND g.openGaps <> '[]' "
         + "ORDER BY g.urgentGap DESC, g.priorityScore DESC")
    List<GoldenRecord> findTodaysTwenty(
        @Param("tenantId") Long tenantId,
        @Param("careManager") String careManager,
        Pageable pageable);
}

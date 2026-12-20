package com.harborview.member.repository;

import com.harborview.member.entity.MergeAudit;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface MergeAuditRepository extends JpaRepository<MergeAudit, Long> {
    List<MergeAudit> findByTenantIdOrderByCreatedAtDesc(Long tenantId);
    long countByTenantId(Long tenantId);
    List<MergeAudit> findAllByOrderByCreatedAtDesc();
}

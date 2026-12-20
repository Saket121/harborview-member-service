package com.harborview.member.repository;

import com.harborview.member.entity.QuarantineRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QuarantineRecordRepository extends JpaRepository<QuarantineRecord, Long> {
    Page<QuarantineRecord> findByTenantId(Long tenantId, Pageable pageable);
    long countByTenantId(Long tenantId);
}

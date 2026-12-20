package com.harborview.member.repository;

import com.harborview.member.entity.IngestLog;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface IngestLogRepository extends JpaRepository<IngestLog, Long> {
    boolean existsByTenantIdAndFileHash(Long tenantId, String fileHash);
    List<IngestLog> findByTenantIdOrderByCreatedAtDesc(Long tenantId);
    List<IngestLog> findAllByOrderByCreatedAtDesc();
}

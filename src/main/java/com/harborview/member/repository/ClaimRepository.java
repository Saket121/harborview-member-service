package com.harborview.member.repository;

import com.harborview.member.entity.Claim;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ClaimRepository extends JpaRepository<Claim, Long> {
    List<Claim> findByTenantIdAndMemberKey(Long tenantId, String memberKey);
    boolean existsByTenantIdAndContentHash(Long tenantId, String contentHash);
    long countByTenantId(Long tenantId);
}

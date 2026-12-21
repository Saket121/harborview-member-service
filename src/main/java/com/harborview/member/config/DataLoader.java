package com.harborview.member.config;

import com.harborview.member.entity.Tenant;
import com.harborview.member.repository.TenantRepository;
import com.harborview.member.service.IngestService;
import com.harborview.member.service.MergeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;


@Slf4j
@Component
@RequiredArgsConstructor
public class DataLoader implements ApplicationRunner {

    private static final int TOTAL_MEMBER_PAGES = 5;

    private final TenantRepository tenantRepo;
    private final IngestService ingestService;
    private final MergeService mergeService;

    @Override
    public void run(ApplicationArguments args) {
        Tenant tenant = tenantRepo.findByName("harborview")
                .orElseGet(() -> {
                    log.info("Creating default tenant: harborview");
                    return tenantRepo.save(new Tenant("harborview"));
                });

        Long tenantId = tenant.getId();
        ingestMemberPages(tenantId);
        ingestClaims(tenantId);

        // Recompute urgent gap flags for all existing records
        mergeService.recomputeUrgentGaps(tenantId);

        log.info("Data loading complete for tenant: harborview (id={})", tenantId);
    }

    private void ingestMemberPages(Long tenantId) {
        for (int i = 1; i <= TOTAL_MEMBER_PAGES; i++) {
            String fileName = "members_page_" + i + ".json";
            try {
                String content = loadResource("data/" + fileName);
                ingestService.ingestMemberPage(tenantId, fileName, content);
            } catch (IOException e) {
                log.warn("Could not load {}: {}", fileName, e.getMessage());
            }
        }
    }

    private void ingestClaims(Long tenantId) {
        try {
            String content = loadResource("data/recent_claims.json");
            ingestService.ingestClaims(tenantId, "recent_claims.json", content);
        } catch (IOException e) {
            log.warn("Could not load recent_claims.json: {}", e.getMessage());
        }
    }

    private String loadResource(String path) throws IOException {
        ClassPathResource resource = new ClassPathResource(path);
        return new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
    }
}

package com.harborview.member.controller;

import com.harborview.member.entity.IngestLog;
import com.harborview.member.entity.MergeAudit;
import com.harborview.member.entity.Tenant;
import com.harborview.member.repository.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;


@Controller
public class AdminController {

    private final TenantRepository tenantRepo;
    private final GoldenRecordRepository goldenRecordRepo;
    private final ClaimRepository claimRepo;
    private final IngestLogRepository ingestLogRepo;
    private final QuarantineRecordRepository quarantineRepo;
    private final MergeAuditRepository mergeAuditRepo;

    public AdminController(TenantRepository tenantRepo,
                           GoldenRecordRepository goldenRecordRepo,
                           ClaimRepository claimRepo,
                           IngestLogRepository ingestLogRepo,
                           QuarantineRecordRepository quarantineRepo,
                           MergeAuditRepository mergeAuditRepo) {
        this.tenantRepo = tenantRepo;
        this.goldenRecordRepo = goldenRecordRepo;
        this.claimRepo = claimRepo;
        this.ingestLogRepo = ingestLogRepo;
        this.quarantineRepo = quarantineRepo;
        this.mergeAuditRepo = mergeAuditRepo;
    }

    /** Redirects root path to the admin dashboard. */
    @GetMapping("/")
    public String root() {
        return "redirect:/admin";
    }

    /** Renders the admin dashboard with per-tenant statistics and recent activity. */
    @GetMapping("/admin")
    public String admin(Model model) {
        List<Tenant> tenants = tenantRepo.findAll();
        Map<String, Map<String, Long>> tenantStats = new LinkedHashMap<>();

        for (Tenant t : tenants) {
            Map<String, Long> stats = new LinkedHashMap<>();
            stats.put("goldenRecords", goldenRecordRepo.countByTenantId(t.getId()));
            stats.put("claims", claimRepo.countByTenantId(t.getId()));
            stats.put("quarantined", quarantineRepo.countByTenantId(t.getId()));
            stats.put("merges", mergeAuditRepo.countByTenantId(t.getId()));
            tenantStats.put(t.getName() + " (id=" + t.getId() + ")", stats);
        }

        List<IngestLog> recentIngests = ingestLogRepo.findAllByOrderByCreatedAtDesc();
        List<MergeAudit> recentMerges = mergeAuditRepo.findAllByOrderByCreatedAtDesc();

        model.addAttribute("tenantStats", tenantStats);
        model.addAttribute("recentIngests", recentIngests);
        model.addAttribute("recentMerges", recentMerges);

        return "admin";
    }
}

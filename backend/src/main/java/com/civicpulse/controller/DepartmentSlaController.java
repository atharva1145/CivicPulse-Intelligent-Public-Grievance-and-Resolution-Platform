package com.civicpulse.controller;

import com.civicpulse.model.Complaint;
import com.civicpulse.model.Department;
import com.civicpulse.model.SlaPolicy;
import com.civicpulse.model.UserAccount;
import com.civicpulse.repository.DepartmentRepository;
import com.civicpulse.repository.UserAccountRepository;
import com.civicpulse.security.AuthenticatedUser;
import com.civicpulse.service.ComplaintService;
import com.civicpulse.service.SlaEngineService;
import java.util.List;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class DepartmentSlaController {

    private final DepartmentRepository departmentRepo;
    private final SlaEngineService slaEngineService;
    private final UserAccountRepository userRepo;
    private final ComplaintService complaintService;

    public DepartmentSlaController(
            DepartmentRepository departmentRepo,
            SlaEngineService slaEngineService,
            UserAccountRepository userRepo,
            ComplaintService complaintService) {
        this.departmentRepo = departmentRepo;
        this.slaEngineService = slaEngineService;
        this.userRepo = userRepo;
        this.complaintService = complaintService;
    }

    @GetMapping("/departments")
    public List<Department> listDepartments() {
        return departmentRepo.findAll();
    }

    @GetMapping("/sla/policies")
    public List<SlaPolicy> listSlaPolicies() {
        return slaEngineService.listPolicies();
    }

    @PostMapping("/sla/evaluate")
    @PreAuthorize("hasAnyRole('OFFICER','ADMIN')")
    public Map<String, Object> evaluateSlas() {
        int transitions = slaEngineService.evaluateAllOpenSlas();
        return Map.of("evaluated", true, "transitionsTriggered", transitions);
    }

    @PostMapping("/sla/escalate/{complaintId}")
    @PreAuthorize("hasAnyRole('OFFICER','ADMIN')")
    public Object forceEscalate(
            @PathVariable Long complaintId,
            @AuthenticationPrincipal AuthenticatedUser user) {
        UserAccount actor = userRepo.findById(user.userId())
                .orElseThrow(() -> new IllegalArgumentException("User not found."));
        Complaint updated = slaEngineService.forceEscalate(complaintId, actor);
        return complaintService.toResponse(updated);
    }

    @PostMapping("/sla/pause/{complaintId}")
    @PreAuthorize("hasAnyRole('OFFICER','ADMIN')")
    public Object pauseSla(
            @PathVariable Long complaintId,
            @RequestBody(required = false) Map<String, String> body,
            @AuthenticationPrincipal AuthenticatedUser user) {
        UserAccount actor = userRepo.findById(user.userId())
                .orElseThrow(() -> new IllegalArgumentException("User not found."));
        String reason = body != null ? body.get("reason") : null;
        Complaint updated = slaEngineService.pauseSla(complaintId, reason, actor);
        return complaintService.toResponse(updated);
    }

    @PostMapping("/sla/resume/{complaintId}")
    @PreAuthorize("hasAnyRole('OFFICER','ADMIN')")
    public Object resumeSla(
            @PathVariable Long complaintId,
            @AuthenticationPrincipal AuthenticatedUser user) {
        UserAccount actor = userRepo.findById(user.userId())
                .orElseThrow(() -> new IllegalArgumentException("User not found."));
        Complaint updated = slaEngineService.resumeSla(complaintId, actor);
        return complaintService.toResponse(updated);
    }
}

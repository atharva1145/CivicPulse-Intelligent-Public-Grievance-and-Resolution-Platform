package com.civicpulse.service;

import com.civicpulse.dto.ComplaintDtos.ComplaintResponse;
import com.civicpulse.dto.ComplaintDtos.CreateComplaintRequest;
import com.civicpulse.model.*;
import com.civicpulse.repository.ComplaintRepository;
import com.civicpulse.repository.UserAccountRepository;
import java.util.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Open311 GeoReport v2 compatible service adapter (read + write).
 */
@Service
public class Open311Service {

    private final ComplaintRepository complaintRepo;
    private final UserAccountRepository userRepo;
    private final ComplaintService complaintService;
    private final PasswordEncoder passwordEncoder;

    public Open311Service(
            ComplaintRepository complaintRepo,
            UserAccountRepository userRepo,
            ComplaintService complaintService,
            PasswordEncoder passwordEncoder) {
        this.complaintRepo = complaintRepo;
        this.userRepo = userRepo;
        this.complaintService = complaintService;
        this.passwordEncoder = passwordEncoder;
    }

    public List<Map<String, Object>> getServices() {
        List<Map<String, Object>> services = new ArrayList<>();
        for (ComplaintCategory cat : ComplaintCategory.values()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("service_code", cat.name());
            item.put("service_name", cat.getDisplayName());
            item.put("description", "Pune Municipal grievance category routed to " + cat.getDefaultDepartmentCode());
            item.put("metadata", false);
            item.put("type", "realtime");
            item.put("keywords", cat.name().toLowerCase().replace('_', ',') + ",civic,pune,pmc");
            item.put("group", cat.getDefaultDepartmentCode());
            services.add(item);
        }
        return services;
    }

    public List<Map<String, Object>> getRequests(String statusFilter, String serviceCode) {
        return complaintRepo.findAllByOrderByCreatedAtDesc().stream()
                .filter(c -> serviceCode == null || serviceCode.isBlank() || c.getCategory().name().equalsIgnoreCase(serviceCode))
                .filter(c -> statusFilter == null || statusFilter.isBlank() || toOpen311Status(c.getStatus()).equalsIgnoreCase(statusFilter))
                .map(this::toOpen311Request)
                .toList();
    }

    public Map<String, Object> getRequestByServiceRequestId(String serviceRequestId) {
        Complaint complaint = complaintRepo.findByServiceRequestId(serviceRequestId)
                .orElseThrow(() -> new IllegalArgumentException("Open311 service_request_id not found: " + serviceRequestId));
        return toOpen311Request(complaint);
    }

    @Transactional
    public List<Map<String, Object>> createRequest(
            String serviceCode,
            double lat,
            double lon,
            String addressString,
            String description,
            String title,
            String severityRaw,
            String email,
            String firstName,
            String lastName,
            String phone) {

        if (serviceCode == null || serviceCode.isBlank()) {
            throw new IllegalArgumentException("Open311 service_code is required.");
        }
        ComplaintCategory category;
        try {
            category = ComplaintCategory.valueOf(serviceCode.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Unsupported Open311 service_code: " + serviceCode);
        }

        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("Open311 description is required.");
        }

        Severity severity = Severity.MEDIUM;
        if (severityRaw != null && !severityRaw.isBlank()) {
            try {
                severity = Severity.valueOf(severityRaw.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                severity = Severity.MEDIUM;
            }
        }

        String reporterEmail = (email != null && !email.isBlank())
                ? email.trim().toLowerCase(Locale.ROOT)
                : "open311-gateway@civicpulse.gov";

        UserAccount reporter = userRepo.findByEmailIgnoreCase(reporterEmail).orElseGet(() -> {
            UserAccount created = new UserAccount();
            String fullName = ((firstName != null ? firstName : "Open311") + " " + (lastName != null ? lastName : "Citizen")).trim();
            created.setFullName(fullName.isBlank() ? "Open311 Reporter" : fullName);
            created.setEmail(reporterEmail);
            created.setPhone(phone != null ? phone : "");
            created.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString()));
            created.setRole(Role.CITIZEN);
            created.setVerificationStatus(VerificationStatus.VERIFIED);
            created.setGovernmentIdNumber("OPEN311-API");
            created.setWardZone("Ward-01 Shivajinagar-Deccan");
            return userRepo.save(created);
        });

        String computedTitle = (title != null && !title.isBlank())
                ? title.trim()
                : category.getDisplayName() + (addressString != null && !addressString.isBlank() ? " at " + addressString : "");
        if (computedTitle.length() > 190) {
            computedTitle = computedTitle.substring(0, 190);
        }

        ComplaintResponse submitted = complaintService.submitComplaint(
                new CreateComplaintRequest(
                        computedTitle,
                        description.trim(),
                        category,
                        severity,
                        lat,
                        lon,
                        addressString,
                        null,
                        null
                ),
                null,
                reporter.getId()
        );

        Map<String, Object> receipt = new LinkedHashMap<>();
        receipt.put("service_request_id", submitted.serviceRequestId());
        receipt.put("service_notice", "Routed to " + (submitted.departmentName() != null ? submitted.departmentName() : "PMC Desk")
                + " | SLA Deadline: " + submitted.slaDeadline());
        receipt.put("account_id", null);
        return List.of(receipt);
    }

    private Map<String, Object> toOpen311Request(Complaint c) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("service_request_id", c.getServiceRequestId());
        map.put("status", toOpen311Status(c.getStatus()));
        map.put("status_notes", c.getResolutionNotes() != null ? c.getResolutionNotes() : "Workflow status: " + c.getStatus().name());
        map.put("service_name", c.getCategory().getDisplayName());
        map.put("service_code", c.getCategory().name());
        map.put("description", c.getDescription());
        map.put("agency_responsible", c.getDepartment() != null ? c.getDepartment().getName() : "PMC Central Desk");
        map.put("service_notice", "SLA Target: " + c.getSlaDeadline());
        map.put("requested_datetime", c.getCreatedAt().toString());
        map.put("updated_datetime", c.getUpdatedAt().toString());
        map.put("expected_datetime", c.getSlaDeadline().toString());
        map.put("address", c.getAddress());
        map.put("lat", c.getLatitude());
        map.put("long", c.getLongitude());
        map.put("media_url", c.getImageUrl());
        return map;
    }

    private String toOpen311Status(ComplaintStatus status) {
        return (status == ComplaintStatus.RESOLVED || status == ComplaintStatus.CLOSED || status == ComplaintStatus.DUPLICATE_LINKED)
                ? "closed"
                : "open";
    }
}

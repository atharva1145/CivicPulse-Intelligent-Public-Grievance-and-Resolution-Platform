package com.civicpulse.service;

import com.civicpulse.model.*;
import com.civicpulse.repository.*;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AssignmentService {

    private final DepartmentRepository departmentRepo;
    private final UserAccountRepository userRepo;
    private final ComplaintTimelineEventRepository timelineRepo;
    private final NotificationQueueService notificationService;

    public AssignmentService(
            DepartmentRepository departmentRepo,
            UserAccountRepository userRepo,
            ComplaintTimelineEventRepository timelineRepo,
            NotificationQueueService notificationService) {
        this.departmentRepo = departmentRepo;
        this.userRepo = userRepo;
        this.timelineRepo = timelineRepo;
        this.notificationService = notificationService;
    }

    @Transactional
    public void autoAssign(Complaint complaint) {
        String deptCode = complaint.getCategory().getDefaultDepartmentCode();
        Department department = departmentRepo.findByCode(deptCode)
                .orElseGet(() -> departmentRepo.findAll().stream().findFirst().orElse(null));

        if (department == null) {
            return;
        }

        complaint.setDepartment(department);

        UserAccount officer = pickBestAssignee(Role.OFFICER, department, complaint.getWardZone());
        UserAccount worker = pickBestAssignee(Role.FIELD_WORKER, department, complaint.getWardZone());

        if (officer != null) {
            complaint.setAssignedOfficer(officer);
            officer.setActiveTaskCount(officer.getActiveTaskCount() + 1);
            userRepo.save(officer);
        }

        if (worker != null) {
            complaint.setAssignedFieldWorker(worker);
            worker.setActiveTaskCount(worker.getActiveTaskCount() + 1);
            userRepo.save(worker);
        }

        complaint.setStatus(ComplaintStatus.ASSIGNED);
        complaint.setAssignedAt(Instant.now());

        String summary = String.format(
                "Auto-routed to %s%s%s",
                department.getName(),
                officer != null ? " (Officer: " + officer.getFullName() + ")" : "",
                worker != null ? ", Field Worker: " + worker.getFullName() : ""
        );

        timelineRepo.save(new ComplaintTimelineEvent(
                complaint,
                "AUTO_ASSIGNED",
                "CivicPulse Assignment Engine",
                "SYSTEM",
                summary
        ));

        if (officer != null) {
            notificationService.publishEvent(
                    officer.getId(),
                    officer.getEmail(),
                    "IN_APP",
                    "COMPLAINT_ASSIGNED",
                    "civicpulse.complaints.assigned",
                    "New Grievance Assigned: " + complaint.getServiceRequestId(),
                    complaint.getTitle() + " (" + complaint.getAddress() + ")",
                    complaint.getId()
            );
        }
        if (worker != null) {
            notificationService.publishEvent(
                    worker.getId(),
                    worker.getEmail(),
                    "SMS_SIM",
                    "FIELD_TASK_DISPATCHED",
                    "civicpulse.field.dispatched",
                    "Field Dispatch: " + complaint.getServiceRequestId(),
                    "Assigned task at " + complaint.getAddress() + " | SLA: " + complaint.getSlaDeadline(),
                    complaint.getId()
            );
        }
    }

    @Transactional
    public void manualReassign(Complaint complaint, String departmentCode, Long officerId, Long fieldWorkerId,
            String note, UserAccount actor) {
        if (departmentCode != null && !departmentCode.isBlank()) {
            Department dept = departmentRepo.findByCode(departmentCode)
                    .orElseThrow(() -> new IllegalArgumentException("Unknown department code: " + departmentCode));
            complaint.setDepartment(dept);
        }

        if (officerId != null) {
            UserAccount prev = complaint.getAssignedOfficer();
            if (prev != null && !prev.getId().equals(officerId) && prev.getActiveTaskCount() > 0) {
                prev.setActiveTaskCount(prev.getActiveTaskCount() - 1);
                userRepo.save(prev);
            }
            UserAccount nextOfficer = userRepo.findById(officerId)
                    .orElseThrow(() -> new IllegalArgumentException("Officer not found."));
            if (prev == null || !prev.getId().equals(officerId)) {
                nextOfficer.setActiveTaskCount(nextOfficer.getActiveTaskCount() + 1);
                userRepo.save(nextOfficer);
            }
            complaint.setAssignedOfficer(nextOfficer);
        }

        if (fieldWorkerId != null) {
            UserAccount prevW = complaint.getAssignedFieldWorker();
            if (prevW != null && !prevW.getId().equals(fieldWorkerId) && prevW.getActiveTaskCount() > 0) {
                prevW.setActiveTaskCount(prevW.getActiveTaskCount() - 1);
                userRepo.save(prevW);
            }
            UserAccount nextWorker = userRepo.findById(fieldWorkerId)
                    .orElseThrow(() -> new IllegalArgumentException("Field worker not found."));
            if (prevW == null || !prevW.getId().equals(fieldWorkerId)) {
                nextWorker.setActiveTaskCount(nextWorker.getActiveTaskCount() + 1);
                userRepo.save(nextWorker);
            }
            complaint.setAssignedFieldWorker(nextWorker);
        }

        if (complaint.getStatus() == ComplaintStatus.SUBMITTED) {
            complaint.setStatus(ComplaintStatus.ASSIGNED);
            complaint.setAssignedAt(Instant.now());
        }

        String msg = "Reassigned to "
                + (complaint.getDepartment() != null ? complaint.getDepartment().getName() : "Department")
                + (complaint.getAssignedFieldWorker() != null ? " / Worker: " + complaint.getAssignedFieldWorker().getFullName() : "")
                + (note != null && !note.isBlank() ? " — " + note : "");

        timelineRepo.save(new ComplaintTimelineEvent(
                complaint,
                "REASSIGNED",
                actor.getFullName(),
                actor.getRole().name(),
                msg
        ));

        if (complaint.getAssignedFieldWorker() != null) {
            notificationService.publishEvent(
                    complaint.getAssignedFieldWorker().getId(),
                    complaint.getAssignedFieldWorker().getEmail(),
                    "IN_APP",
                    "FIELD_TASK_REASSIGNED",
                    "civicpulse.field.dispatched",
                    "Task Assigned: " + complaint.getServiceRequestId(),
                    msg,
                    complaint.getId()
            );
        }
    }

    public void releaseWorkloadOnClose(Complaint complaint) {
        if (complaint.getAssignedFieldWorker() != null && complaint.getAssignedFieldWorker().getActiveTaskCount() > 0) {
            UserAccount worker = complaint.getAssignedFieldWorker();
            worker.setActiveTaskCount(worker.getActiveTaskCount() - 1);
            userRepo.save(worker);
        }
        if (complaint.getAssignedOfficer() != null && complaint.getAssignedOfficer().getActiveTaskCount() > 0) {
            UserAccount officer = complaint.getAssignedOfficer();
            officer.setActiveTaskCount(officer.getActiveTaskCount() - 1);
            userRepo.save(officer);
        }
    }

    private UserAccount pickBestAssignee(Role role, Department department, String wardZone) {
        List<UserAccount> deptCandidates = userRepo.findByRoleAndDepartmentOrderByActiveTaskCountAsc(role, department);
        List<UserAccount> pool = deptCandidates.isEmpty()
                ? userRepo.findByRoleOrderByActiveTaskCountAsc(role)
                : deptCandidates;

        if (pool.isEmpty()) {
            return null;
        }

        // Prefer matching ward zone when workload is balanced (within +1 task of minimum)
        int minLoad = pool.get(0).getActiveTaskCount();
        if (wardZone != null && !wardZone.isBlank()) {
            return pool.stream()
                    .filter(u -> u.getActiveTaskCount() <= minLoad + 1)
                    .filter(u -> wardZone.equalsIgnoreCase(u.getWardZone()))
                    .min(Comparator.comparingInt(UserAccount::getActiveTaskCount))
                    .orElse(pool.get(0));
        }
        return pool.get(0);
    }
}

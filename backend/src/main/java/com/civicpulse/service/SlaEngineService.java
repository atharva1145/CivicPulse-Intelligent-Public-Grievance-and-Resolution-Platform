package com.civicpulse.service;

import com.civicpulse.model.*;
import com.civicpulse.repository.ComplaintRepository;
import com.civicpulse.repository.ComplaintTimelineEventRepository;
import com.civicpulse.repository.SlaPolicyRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SlaEngineService {

    private static final Set<ComplaintStatus> OPEN_STATUSES = Set.of(
            ComplaintStatus.SUBMITTED,
            ComplaintStatus.ASSIGNED,
            ComplaintStatus.IN_PROGRESS,
            ComplaintStatus.REOPENED
    );

    private final SlaPolicyRepository policyRepo;
    private final ComplaintRepository complaintRepo;
    private final ComplaintTimelineEventRepository timelineRepo;
    private final NotificationQueueService notificationService;

    public SlaEngineService(
            SlaPolicyRepository policyRepo,
            ComplaintRepository complaintRepo,
            ComplaintTimelineEventRepository timelineRepo,
            NotificationQueueService notificationService) {
        this.policyRepo = policyRepo;
        this.complaintRepo = complaintRepo;
        this.timelineRepo = timelineRepo;
        this.notificationService = notificationService;
    }

    public Instant computeDeadline(ComplaintCategory category, Severity severity, Instant start) {
        int targetHours = policyRepo.findByCategoryAndSeverity(category, severity)
                .map(SlaPolicy::getTargetHours)
                .orElseGet(() -> Math.max(4, (int) Math.round(category.getDefaultSlaHours() * severity.getSlaMultiplier())));
        return start.plus(Duration.ofHours(targetHours));
    }

    public List<SlaPolicy> listPolicies() {
        return policyRepo.findAll();
    }

    @Scheduled(fixedDelayString = "${civicpulse.sla.check-interval-ms:60000}")
    @Transactional
    public void scheduledMonitor() {
        evaluateAllOpenSlas();
    }

    @Transactional
    public int evaluateAllOpenSlas() {
        Instant now = Instant.now();
        List<Complaint> openComplaints = complaintRepo.findByStatusIn(OPEN_STATUSES);
        int transitions = 0;

        for (Complaint complaint : openComplaints) {
            if (evaluateSingle(complaint, now)) {
                transitions++;
            }
        }
        return transitions;
    }

    public boolean evaluateSingle(Complaint complaint, Instant now) {
        if (!OPEN_STATUSES.contains(complaint.getStatus()) || complaint.isSlaPaused()) {
            return false;
        }
        Instant created = complaint.getCreatedAt();
        Instant deadline = complaint.getSlaDeadline();
        long totalSeconds = Math.max(60L, Duration.between(created, deadline).getSeconds());
        long elapsedSeconds = Duration.between(created, now).getSeconds();
        double elapsedRatio = (double) elapsedSeconds / totalSeconds;

        boolean changed = false;
        if (now.isAfter(deadline)) {
            long overdueHours = Math.max(0L, Duration.between(deadline, now).toHours());
            int targetEscalation = overdueHours >= 12 ? 3 : (overdueHours >= 4 ? 2 : 1);

            if (complaint.getSlaStatus() != SlaStatus.BREACHED || complaint.getEscalationLevel() < targetEscalation) {
                complaint.setSlaStatus(SlaStatus.BREACHED);
                int prevLevel = complaint.getEscalationLevel();
                int newLevel = Math.max(prevLevel, targetEscalation);
                complaint.setEscalationLevel(newLevel);
                complaint.setEscalatedAt(now);
                complaintRepo.save(complaint);

                String tierRole = switch (newLevel) {
                    case 1 -> "L1 Department Duty Officer";
                    case 2 -> "L2 Ward Executive Engineer";
                    default -> "L3 Municipal Commissioner";
                };

                String message = String.format(
                        "SLA breached (Escalation L%d -> %s). Deadline was %s.",
                        newLevel, tierRole, deadline
                );

                timelineRepo.save(new ComplaintTimelineEvent(
                        complaint,
                        "SLA_ESCALATED",
                        "CivicPulse SLA Engine",
                        "SYSTEM",
                        message
                ));

                Long recipientId = complaint.getAssignedOfficer() != null ? complaint.getAssignedOfficer().getId() : null;
                String recipientEmail = complaint.getDepartment() != null
                        ? complaint.getDepartment().getContactEmail()
                        : "commissioner@civicpulse.gov";

                notificationService.publishEvent(
                        recipientId,
                        recipientEmail,
                        "EMAIL_SIM",
                        "SLA_ESCALATED_L" + newLevel,
                        "civicpulse.sla.escalated",
                        "SLA BREACH L" + newLevel + ": " + complaint.getServiceRequestId(),
                        complaint.getTitle() + " — " + message,
                        complaint.getId()
                );
                changed = true;
            }
        } else if (elapsedRatio >= 0.75 && complaint.getSlaStatus() == SlaStatus.ON_TRACK) {
            complaint.setSlaStatus(SlaStatus.AT_RISK);
            complaintRepo.save(complaint);

            timelineRepo.save(new ComplaintTimelineEvent(
                    complaint,
                    "SLA_WARNING",
                    "CivicPulse SLA Engine",
                    "SYSTEM",
                    "SLA threshold reached (75% of resolution window elapsed)."
            ));

            if (complaint.getAssignedOfficer() != null) {
                notificationService.publishEvent(
                        complaint.getAssignedOfficer().getId(),
                        complaint.getAssignedOfficer().getEmail(),
                        "IN_APP",
                        "SLA_AT_RISK",
                        "civicpulse.sla.warnings",
                        "SLA Warning: " + complaint.getServiceRequestId(),
                        "75% of SLA window elapsed for " + complaint.getTitle(),
                        complaint.getId()
                );
            }
            changed = true;
        }
        return changed;
    }

    @Transactional
    public Complaint forceEscalate(Long complaintId, UserAccount actor) {
        Complaint complaint = complaintRepo.findById(complaintId)
                .orElseThrow(() -> new IllegalArgumentException("Complaint not found."));
        int nextLevel = Math.min(3, complaint.getEscalationLevel() + 1);
        complaint.setEscalationLevel(nextLevel);
        complaint.setSlaStatus(SlaStatus.BREACHED);
        complaint.setEscalatedAt(Instant.now());
        Complaint saved = complaintRepo.save(complaint);

        timelineRepo.save(new ComplaintTimelineEvent(
                saved,
                "SLA_ESCALATED",
                actor.getFullName(),
                actor.getRole().name(),
                "Manual escalation triggered to Level " + nextLevel + "."
        ));

        notificationService.publishEvent(
                saved.getAssignedOfficer() != null ? saved.getAssignedOfficer().getId() : null,
                saved.getDepartment() != null ? saved.getDepartment().getContactEmail() : "commissioner@civicpulse.gov",
                "EMAIL_SIM",
                "SLA_ESCALATED_L" + nextLevel,
                "civicpulse.sla.escalated",
                "Manual Escalation L" + nextLevel + ": " + saved.getServiceRequestId(),
                saved.getTitle() + " escalated by " + actor.getFullName(),
                saved.getId()
        );
        return saved;
    }

    @Transactional
    public Complaint pauseSla(Long complaintId, String reason, UserAccount actor) {
        Complaint complaint = complaintRepo.findById(complaintId)
                .orElseThrow(() -> new IllegalArgumentException("Complaint not found."));
        if (complaint.isSlaPaused()) {
            return complaint;
        }
        String cleanReason = (reason != null && !reason.isBlank())
                ? reason.trim()
                : "Awaiting external utility/traffic police clearance";
        complaint.setSlaPaused(true);
        complaint.setSlaPauseReason(cleanReason);
        complaint.setSlaPausedAt(Instant.now());
        Complaint saved = complaintRepo.save(complaint);

        timelineRepo.save(new ComplaintTimelineEvent(
                saved,
                "SLA_PAUSED",
                actor.getFullName(),
                actor.getRole().name(),
                "SLA clock paused: " + cleanReason
        ));
        return saved;
    }

    @Transactional
    public Complaint resumeSla(Long complaintId, UserAccount actor) {
        Complaint complaint = complaintRepo.findById(complaintId)
                .orElseThrow(() -> new IllegalArgumentException("Complaint not found."));
        if (!complaint.isSlaPaused()) {
            return complaint;
        }
        Instant now = Instant.now();
        long pausedSeconds = complaint.getSlaPausedAt() != null
                ? Math.max(0L, Duration.between(complaint.getSlaPausedAt(), now).getSeconds())
                : 0L;
        complaint.setSlaDeadline(complaint.getSlaDeadline().plusSeconds(pausedSeconds));
        complaint.setSlaPaused(false);
        complaint.setSlaPauseReason(null);
        complaint.setSlaPausedAt(null);
        Complaint saved = complaintRepo.save(complaint);

        timelineRepo.save(new ComplaintTimelineEvent(
                saved,
                "SLA_RESUMED",
                actor.getFullName(),
                actor.getRole().name(),
                "SLA clock resumed (extended deadline by " + (pausedSeconds / 60) + " min)."
        ));
        return saved;
    }
}

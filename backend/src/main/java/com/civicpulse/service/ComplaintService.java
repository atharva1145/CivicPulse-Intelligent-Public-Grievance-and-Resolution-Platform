package com.civicpulse.service;

import com.civicpulse.dto.ComplaintDtos.*;
import com.civicpulse.model.*;
import com.civicpulse.repository.ComplaintRepository;
import com.civicpulse.repository.ComplaintTimelineEventRepository;
import com.civicpulse.repository.ComplaintUpvoteRepository;
import com.civicpulse.repository.UserAccountRepository;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ComplaintService {

    private static final double MAX_FIELD_GEOFENCE_METERS = 250.0;

    private final ComplaintRepository complaintRepo;
    private final ComplaintTimelineEventRepository timelineRepo;
    private final ComplaintUpvoteRepository upvoteRepo;
    private final UserAccountRepository userRepo;
    private final AssignmentService assignmentService;
    private final SlaEngineService slaEngineService;
    private final GeocodingService geocodingService;
    private final StorageService storageService;
    private final NotificationQueueService notificationService;

    public ComplaintService(
            ComplaintRepository complaintRepo,
            ComplaintTimelineEventRepository timelineRepo,
            ComplaintUpvoteRepository upvoteRepo,
            UserAccountRepository userRepo,
            AssignmentService assignmentService,
            SlaEngineService slaEngineService,
            GeocodingService geocodingService,
            StorageService storageService,
            NotificationQueueService notificationService) {
        this.complaintRepo = complaintRepo;
        this.timelineRepo = timelineRepo;
        this.upvoteRepo = upvoteRepo;
        this.userRepo = userRepo;
        this.assignmentService = assignmentService;
        this.slaEngineService = slaEngineService;
        this.geocodingService = geocodingService;
        this.storageService = storageService;
        this.notificationService = notificationService;
    }

    @Transactional
    public ComplaintResponse submitComplaint(CreateComplaintRequest req, MultipartFile photo, Long citizenId) {
        if (req.title() == null || req.title().isBlank() || req.description() == null || req.description().isBlank()) {
            throw new IllegalArgumentException("Complaint title and description are required.");
        }
        if (req.category() == null) {
            throw new IllegalArgumentException("Complaint category is required.");
        }

        UserAccount citizen = userRepo.findById(citizenId)
                .orElseThrow(() -> new IllegalArgumentException("Citizen account not found."));

        if (citizen.getRole() == Role.CITIZEN && citizen.getVerificationStatus() != VerificationStatus.VERIFIED) {
            throw new IllegalStateException(
                    "Citizen identity verification required: complete OTP verification before submitting a grievance.");
        }

        // If citizen chose to link/co-sign an existing duplicate complaint
        if (req.linkDuplicateToId() != null) {
            return linkToExistingComplaint(req, photo, citizen);
        }

        String address = req.address();
        String wardZone = req.wardZone();
        if (address == null || address.isBlank() || wardZone == null || wardZone.isBlank()) {
            var geo = geocodingService.reverseGeocode(req.latitude(), req.longitude());
            if (address == null || address.isBlank()) {
                address = String.valueOf(geo.get("address"));
            }
            if (wardZone == null || wardZone.isBlank()) {
                wardZone = String.valueOf(geo.get("wardZone"));
            }
        }

        Severity severity = req.severity() != null ? req.severity() : Severity.MEDIUM;
        Instant now = Instant.now();

        Complaint complaint = new Complaint();
        complaint.setServiceRequestId(generateServiceRequestId());
        complaint.setTitle(req.title().trim());
        complaint.setDescription(req.description().trim());
        complaint.setCategory(req.category());
        complaint.setSeverity(severity);
        complaint.setStatus(ComplaintStatus.SUBMITTED);
        complaint.setLatitude(req.latitude());
        complaint.setLongitude(req.longitude());
        complaint.setAddress(address);
        complaint.setWardZone(wardZone);
        complaint.setCitizen(citizen);
        complaint.setCreatedAt(now);
        complaint.setUpdatedAt(now);
        complaint.setSlaDeadline(slaEngineService.computeDeadline(req.category(), severity, now));
        complaint.setSlaStatus(SlaStatus.ON_TRACK);

        if (photo != null && !photo.isEmpty()) {
            complaint.setImageUrl(storageService.storeImage(photo, "issue"));
            try {
                complaint.setImagePhash(DuplicateDetectionService.computeImageHash(photo.getBytes()));
            } catch (IOException ignored) {
                // optional pHash calculation
            }
        }

        Complaint saved = complaintRepo.save(complaint);

        timelineRepo.save(new ComplaintTimelineEvent(
                saved,
                "CREATED",
                citizen.getFullName(),
                citizen.getRole().name(),
                "Submitted grievance " + saved.getServiceRequestId() + " (" + req.category().getDisplayName() + ")"
        ));

        assignmentService.autoAssign(saved);
        saved = complaintRepo.save(saved);

        notificationService.publishEvent(
                citizen.getId(),
                citizen.getEmail(),
                "EMAIL_SIM",
                "COMPLAINT_ACKNOWLEDGED",
                "civicpulse.complaints.created",
                "Grievance Registered: " + saved.getServiceRequestId(),
                "Your grievance has been routed to "
                        + (saved.getDepartment() != null ? saved.getDepartment().getName() : "Municipal Desk")
                        + ". SLA Deadline: " + saved.getSlaDeadline(),
                saved.getId()
        );

        return toResponse(saved);
    }

    private ComplaintResponse linkToExistingComplaint(CreateComplaintRequest req, MultipartFile photo, UserAccount citizen) {
        Complaint master = complaintRepo.findById(req.linkDuplicateToId())
                .orElseThrow(() -> new IllegalArgumentException("Master complaint not found."));
        while (master.getMasterComplaint() != null) {
            master = master.getMasterComplaint();
        }

        master.setUpvoteCount(master.getUpvoteCount() + 1);
        master.setDuplicateCount(master.getDuplicateCount() + 1);
        maybeBoostPriorityOnSupport(master);
        complaintRepo.save(master);

        Complaint linked = new Complaint();
        linked.setServiceRequestId(generateServiceRequestId());
        linked.setTitle(req.title().trim());
        linked.setDescription(req.description().trim());
        linked.setCategory(req.category());
        linked.setSeverity(req.severity() != null ? req.severity() : master.getSeverity());
        linked.setStatus(ComplaintStatus.DUPLICATE_LINKED);
        linked.setLatitude(req.latitude());
        linked.setLongitude(req.longitude());
        linked.setAddress(req.address() != null && !req.address().isBlank() ? req.address() : master.getAddress());
        linked.setWardZone(req.wardZone() != null && !req.wardZone().isBlank() ? req.wardZone() : master.getWardZone());
        linked.setCitizen(citizen);
        linked.setDepartment(master.getDepartment());
        linked.setMasterComplaint(master);
        linked.setSlaDeadline(master.getSlaDeadline());
        linked.setSlaStatus(master.getSlaStatus());
        if (photo != null && !photo.isEmpty()) {
            linked.setImageUrl(storageService.storeImage(photo, "dup"));
        }

        Complaint savedLinked = complaintRepo.save(linked);
        timelineRepo.save(new ComplaintTimelineEvent(
                master,
                "DUPLICATE_LINKED",
                citizen.getFullName(),
                citizen.getRole().name(),
                "Citizen co-signed duplicate report " + savedLinked.getServiceRequestId()
                        + " (Total supporters: " + master.getUpvoteCount() + ")"
        ));
        timelineRepo.save(new ComplaintTimelineEvent(
                savedLinked,
                "DUPLICATE_LINKED",
                citizen.getFullName(),
                citizen.getRole().name(),
                "Merged into active master ticket " + master.getServiceRequestId()
        ));

        return toResponse(savedLinked);
    }

    @Transactional
    public ComplaintResponse upvoteComplaint(Long complaintId, Long userId) {
        Complaint complaint = complaintRepo.findById(complaintId)
                .orElseThrow(() -> new IllegalArgumentException("Complaint not found."));
        UserAccount user = userRepo.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found."));

        if (upvoteRepo.existsByComplaintIdAndUserId(complaintId, userId)) {
            throw new IllegalStateException("You have already supported this civic issue.");
        }
        upvoteRepo.save(new ComplaintUpvote(complaint, user));

        complaint.setUpvoteCount(complaint.getUpvoteCount() + 1);
        maybeBoostPriorityOnSupport(complaint);
        Complaint saved = complaintRepo.save(complaint);
        timelineRepo.save(new ComplaintTimelineEvent(
                saved,
                "UPVOTED",
                user.getFullName(),
                user.getRole().name(),
                "Supported this civic issue (total supporters: " + saved.getUpvoteCount() + ")"
        ));
        return toResponse(saved);
    }

    private void maybeBoostPriorityOnSupport(Complaint complaint) {
        int supporters = complaint.getUpvoteCount();
        Severity targetSeverity = complaint.getSeverity();
        if (supporters >= 15 && complaint.getSeverity() != Severity.CRITICAL) {
            targetSeverity = Severity.CRITICAL;
        } else if (supporters >= 8 && (complaint.getSeverity() == Severity.LOW || complaint.getSeverity() == Severity.MEDIUM)) {
            targetSeverity = Severity.HIGH;
        }
        if (targetSeverity != complaint.getSeverity()) {
            Severity prev = complaint.getSeverity();
            complaint.setSeverity(targetSeverity);
            Instant tighterDeadline = slaEngineService.computeDeadline(
                    complaint.getCategory(), targetSeverity, complaint.getCreatedAt());
            if (tighterDeadline.isBefore(complaint.getSlaDeadline())) {
                complaint.setSlaDeadline(tighterDeadline);
            }
            timelineRepo.save(new ComplaintTimelineEvent(
                    complaint,
                    "PRIORITY_BOOSTED",
                    "CivicPulse Community Engine",
                    "SYSTEM",
                    String.format("Auto-escalated severity %s -> %s after reaching %d citizen supporters.",
                            prev.name(), targetSeverity.name(), supporters)
            ));
            notificationService.publishEvent(
                    complaint.getAssignedOfficer() != null ? complaint.getAssignedOfficer().getId() : null,
                    complaint.getDepartment() != null ? complaint.getDepartment().getContactEmail() : "pmc-desk@civicpulse.gov",
                    "IN_APP",
                    "PRIORITY_BOOSTED",
                    "civicpulse.complaints.updated",
                    "Priority Escalated (" + targetSeverity.name() + "): " + complaint.getServiceRequestId(),
                    complaint.getTitle() + " reached " + supporters + " citizen supporters.",
                    complaint.getId()
            );
        }
    }

    @Transactional
    public ComplaintResponse startFieldWork(Long complaintId, FieldStartRequest req, Long actorId) {
        Complaint complaint = complaintRepo.findById(complaintId)
                .orElseThrow(() -> new IllegalArgumentException("Complaint not found."));
        UserAccount actor = userRepo.findById(actorId)
                .orElseThrow(() -> new IllegalArgumentException("User not found."));

        complaint.setStatus(ComplaintStatus.IN_PROGRESS);
        if (complaint.getStartedAt() == null) {
            complaint.setStartedAt(Instant.now());
        }
        if (req != null && req.checkInLat() != null && req.checkInLng() != null) {
            complaint.setFieldCheckInLat(req.checkInLat());
            complaint.setFieldCheckInLng(req.checkInLng());
        }
        Complaint saved = complaintRepo.save(complaint);

        String note = (req != null && req.note() != null && !req.note().isBlank())
                ? req.note()
                : "Field team checked in on-site and started repair work.";
        timelineRepo.save(new ComplaintTimelineEvent(
                saved,
                "FIELD_STARTED",
                actor.getFullName(),
                actor.getRole().name(),
                note
        ));

        notificationService.publishEvent(
                saved.getCitizen().getId(),
                saved.getCitizen().getEmail(),
                "IN_APP",
                "WORK_IN_PROGRESS",
                "civicpulse.complaints.updated",
                "Field Team On Site: " + saved.getServiceRequestId(),
                actor.getFullName() + " started resolving: " + saved.getTitle(),
                saved.getId()
        );
        return toResponse(saved);
    }

    @Transactional
    public ComplaintResponse resolveComplaint(Long complaintId, ResolveComplaintRequest req, MultipartFile evidencePhoto,
            Long actorId) {
        Complaint complaint = complaintRepo.findById(complaintId)
                .orElseThrow(() -> new IllegalArgumentException("Complaint not found."));
        UserAccount actor = userRepo.findById(actorId)
                .orElseThrow(() -> new IllegalArgumentException("User not found."));

        if (req == null || req.resolutionNotes() == null || req.resolutionNotes().isBlank()) {
            throw new IllegalArgumentException("Resolution notes are required to complete a task.");
        }

        String geofenceTag = "";
        if (req.checkInLat() != null && req.checkInLng() != null) {
            double distMeters = DuplicateDetectionService.haversineMeters(
                    complaint.getLatitude(), complaint.getLongitude(),
                    req.checkInLat(), req.checkInLng()
            );
            if (actor.getRole() == Role.FIELD_WORKER && distMeters > MAX_FIELD_GEOFENCE_METERS) {
                throw new IllegalStateException(String.format(
                        "Field check-in location is %.0fm from the grievance site (max %.0fm allowed). Officer override required.",
                        distMeters, MAX_FIELD_GEOFENCE_METERS));
            }
            geofenceTag = String.format(" [GPS verified %.0fm from site]", distMeters);
            complaint.setFieldCheckInLat(req.checkInLat());
            complaint.setFieldCheckInLng(req.checkInLng());
        }

        Instant now = Instant.now();
        complaint.setStatus(ComplaintStatus.RESOLVED);
        complaint.setResolvedAt(now);
        complaint.setResolutionNotes(req.resolutionNotes().trim());
        if (evidencePhoto != null && !evidencePhoto.isEmpty()) {
            complaint.setResolutionImageUrl(storageService.storeImage(evidencePhoto, "resolved"));
        }

        complaint.setSlaStatus(now.isAfter(complaint.getSlaDeadline()) ? SlaStatus.BREACHED : SlaStatus.MET);
        assignmentService.releaseWorkloadOnClose(complaint);

        Complaint saved = complaintRepo.save(complaint);
        timelineRepo.save(new ComplaintTimelineEvent(
                saved,
                "RESOLVED",
                actor.getFullName(),
                actor.getRole().name(),
                "Marked resolved" + geofenceTag + ": " + saved.getResolutionNotes()
        ));

        notificationService.publishEvent(
                saved.getCitizen().getId(),
                saved.getCitizen().getEmail(),
                "EMAIL_SIM",
                "COMPLAINT_RESOLVED",
                "civicpulse.complaints.resolved",
                "Issue Resolved: " + saved.getServiceRequestId(),
                "Your complaint \"" + saved.getTitle() + "\" has been resolved. Please review the evidence and submit feedback.",
                saved.getId()
        );

        return toResponse(saved);
    }

    @Transactional
    public ComplaintResponse submitFeedback(Long complaintId, FeedbackRequest req, Long citizenId) {
        Complaint complaint = complaintRepo.findById(complaintId)
                .orElseThrow(() -> new IllegalArgumentException("Complaint not found."));
        UserAccount citizen = userRepo.findById(citizenId)
                .orElseThrow(() -> new IllegalArgumentException("Citizen not found."));

        if (!complaint.getCitizen().getId().equals(citizenId) && citizen.getRole() != Role.ADMIN) {
            throw new IllegalArgumentException("Only the reporting citizen can rate or reopen this grievance.");
        }
        if (req.rating() < 1 || req.rating() > 5) {
            throw new IllegalArgumentException("Rating must be between 1 and 5.");
        }

        complaint.setCitizenRating(req.rating());
        complaint.setCitizenFeedback(req.comment());

        if (req.reopen()) {
            complaint.setStatus(ComplaintStatus.REOPENED);
            complaint.setSlaDeadline(Instant.now().plus(Duration.ofHours(12)));
            complaint.setSlaStatus(SlaStatus.AT_RISK);
            timelineRepo.save(new ComplaintTimelineEvent(
                    complaint,
                    "REOPENED",
                    citizen.getFullName(),
                    citizen.getRole().name(),
                    "Citizen reopened grievance (Rating " + req.rating() + "/5): "
                            + (req.comment() == null ? "" : req.comment())
            ));
        } else {
            complaint.setStatus(ComplaintStatus.CLOSED);
            timelineRepo.save(new ComplaintTimelineEvent(
                    complaint,
                    "FEEDBACK_SUBMITTED",
                    citizen.getFullName(),
                    citizen.getRole().name(),
                    "Citizen confirmed resolution (" + req.rating() + "/5): "
                            + (req.comment() == null ? "Satisfied" : req.comment())
            ));
        }

        return toResponse(complaintRepo.save(complaint));
    }

    @Transactional
    public ComplaintResponse manualAssign(Long complaintId, AssignRequest req, Long actorId) {
        Complaint complaint = complaintRepo.findById(complaintId)
                .orElseThrow(() -> new IllegalArgumentException("Complaint not found."));
        UserAccount actor = userRepo.findById(actorId)
                .orElseThrow(() -> new IllegalArgumentException("Actor not found."));

        assignmentService.manualReassign(
                complaint,
                req.departmentCode(),
                req.officerId(),
                req.fieldWorkerId(),
                req.note(),
                actor
        );
        return toResponse(complaintRepo.save(complaint));
    }

    public List<ComplaintResponse> listComplaints(ComplaintCategory category, ComplaintStatus status, String wardZone,
            Long citizenId, Long fieldWorkerId) {
        List<Complaint> base;
        if (citizenId != null) {
            base = complaintRepo.findByCitizenIdOrderByCreatedAtDesc(citizenId);
        } else if (fieldWorkerId != null) {
            base = complaintRepo.findByAssignedFieldWorkerIdOrderBySlaDeadlineAsc(fieldWorkerId);
        } else {
            base = complaintRepo.findAllByOrderByCreatedAtDesc();
        }

        return base.stream()
                .filter(c -> category == null || c.getCategory() == category)
                .filter(c -> status == null || c.getStatus() == status)
                .filter(c -> wardZone == null || wardZone.isBlank() || wardZone.equalsIgnoreCase(c.getWardZone()))
                .map(this::toResponse)
                .toList();
    }

    public ComplaintDetailResponse getComplaintDetail(Long id) {
        Complaint complaint = complaintRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Complaint not found."));
        List<TimelineEventDto> timeline = timelineRepo.findByComplaintIdOrderByCreatedAtAsc(id).stream()
                .map(e -> new TimelineEventDto(
                        e.getId(),
                        e.getEventType(),
                        e.getActorName(),
                        e.getActorRole(),
                        e.getMessage(),
                        e.getCreatedAt()
                ))
                .toList();
        return new ComplaintDetailResponse(toResponse(complaint), timeline);
    }

    public ComplaintResponse toResponse(Complaint c) {
        long secondsRemaining = Duration.between(Instant.now(), c.getSlaDeadline()).getSeconds();
        return new ComplaintResponse(
                c.getId(),
                c.getServiceRequestId(),
                c.getTitle(),
                c.getDescription(),
                c.getCategory(),
                c.getCategory().getDisplayName(),
                c.getSeverity(),
                c.getStatus(),
                c.getLatitude(),
                c.getLongitude(),
                c.getAddress(),
                c.getWardZone(),
                c.getImageUrl(),
                c.getCitizen() != null ? c.getCitizen().getId() : null,
                c.getCitizen() != null ? c.getCitizen().getFullName() : null,
                c.getCitizen() != null && c.getCitizen().getVerificationStatus() == VerificationStatus.VERIFIED,
                c.getDepartment() != null ? c.getDepartment().getCode() : null,
                c.getDepartment() != null ? c.getDepartment().getName() : null,
                c.getAssignedOfficer() != null ? c.getAssignedOfficer().getId() : null,
                c.getAssignedOfficer() != null ? c.getAssignedOfficer().getFullName() : null,
                c.getAssignedFieldWorker() != null ? c.getAssignedFieldWorker().getId() : null,
                c.getAssignedFieldWorker() != null ? c.getAssignedFieldWorker().getFullName() : null,
                c.getMasterComplaint() != null ? c.getMasterComplaint().getId() : null,
                c.getMasterComplaint() != null ? c.getMasterComplaint().getServiceRequestId() : null,
                c.getUpvoteCount(),
                c.getDuplicateCount(),
                c.getSlaDeadline(),
                c.getSlaStatus(),
                secondsRemaining,
                c.getEscalationLevel(),
                c.isSlaPaused(),
                c.getSlaPauseReason(),
                c.getSlaPausedAt(),
                c.getEscalatedAt(),
                c.getAssignedAt(),
                c.getStartedAt(),
                c.getResolvedAt(),
                c.getResolutionNotes(),
                c.getResolutionImageUrl(),
                c.getCitizenRating(),
                c.getCitizenFeedback(),
                c.getCreatedAt(),
                c.getUpdatedAt()
        );
    }

    private String generateServiceRequestId() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
        return "CP-2026-" + suffix;
    }
}

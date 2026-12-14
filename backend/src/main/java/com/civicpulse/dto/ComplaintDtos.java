package com.civicpulse.dto;

import com.civicpulse.model.ComplaintCategory;
import com.civicpulse.model.ComplaintStatus;
import com.civicpulse.model.Severity;
import com.civicpulse.model.SlaStatus;
import java.time.Instant;
import java.util.List;

public record ComplaintDtos() {

    public record DuplicateCandidate(
            Long complaintId,
            String serviceRequestId,
            String title,
            String address,
            ComplaintCategory category,
            ComplaintStatus status,
            double distanceMeters,
            double textSimilarity,
            double combinedScore,
            int upvoteCount,
            boolean exactPhotoMatch
    ) {}

    public record DuplicateCheckRequest(
            String title,
            String description,
            ComplaintCategory category,
            double latitude,
            double longitude,
            String imagePhash
    ) {
        public DuplicateCheckRequest(String title, String description, ComplaintCategory category, double latitude, double longitude) {
            this(title, description, category, latitude, longitude, null);
        }
    }

    public record DuplicateCheckResponse(
            boolean potentialDuplicateFound,
            List<DuplicateCandidate> candidates
    ) {}

    public record CategorySuggestionRequest(
            String title,
            String description
    ) {}

    public record CategorySuggestionResponse(
            ComplaintCategory suggestedCategory,
            String categoryDisplayName,
            Severity suggestedSeverity,
            double confidence,
            String matchedKeywords
    ) {}

    public record CreateComplaintRequest(
            String title,
            String description,
            ComplaintCategory category,
            Severity severity,
            double latitude,
            double longitude,
            String address,
            String wardZone,
            Long linkDuplicateToId
    ) {}

    public record TimelineEventDto(
            Long id,
            String eventType,
            String actorName,
            String actorRole,
            String message,
            Instant createdAt
    ) {}

    public record ComplaintResponse(
            Long id,
            String serviceRequestId,
            String title,
            String description,
            ComplaintCategory category,
            String categoryDisplayName,
            Severity severity,
            ComplaintStatus status,
            double latitude,
            double longitude,
            String address,
            String wardZone,
            String imageUrl,
            Long citizenId,
            String citizenName,
            boolean citizenVerified,
            String departmentCode,
            String departmentName,
            Long assignedOfficerId,
            String assignedOfficerName,
            Long assignedFieldWorkerId,
            String assignedFieldWorkerName,
            Long masterComplaintId,
            String masterServiceRequestId,
            int upvoteCount,
            int duplicateCount,
            Instant slaDeadline,
            SlaStatus slaStatus,
            long secondsRemaining,
            int escalationLevel,
            boolean slaPaused,
            String slaPauseReason,
            Instant slaPausedAt,
            Instant escalatedAt,
            Instant assignedAt,
            Instant startedAt,
            Instant resolvedAt,
            String resolutionNotes,
            String resolutionImageUrl,
            Integer citizenRating,
            String citizenFeedback,
            Instant createdAt,
            Instant updatedAt
    ) {}

    public record ComplaintDetailResponse(
            ComplaintResponse complaint,
            List<TimelineEventDto> timeline
    ) {}

    public record AssignRequest(
            String departmentCode,
            Long officerId,
            Long fieldWorkerId,
            String note
    ) {}

    public record FieldStartRequest(
            Double checkInLat,
            Double checkInLng,
            String note
    ) {}

    public record ResolveComplaintRequest(
            String resolutionNotes,
            Double checkInLat,
            Double checkInLng
    ) {}

    public record FeedbackRequest(
            int rating,
            String comment,
            boolean reopen
    ) {}
}

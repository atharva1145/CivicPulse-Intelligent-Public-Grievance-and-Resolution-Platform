package com.civicpulse.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "complaints", indexes = {
        @Index(name = "idx_complaints_category_status", columnList = "category,status"),
        @Index(name = "idx_complaints_service_req_id", columnList = "serviceRequestId", unique = true),
        @Index(name = "idx_complaints_sla_deadline", columnList = "slaDeadline")
})
public class Complaint {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 32)
    private String serviceRequestId;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 2000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private ComplaintCategory category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Severity severity = Severity.MEDIUM;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private ComplaintStatus status = ComplaintStatus.SUBMITTED;

    @Column(nullable = false)
    private double latitude;

    @Column(nullable = false)
    private double longitude;

    @Column(nullable = false, length = 300)
    private String address;

    @Column(length = 80)
    private String wardZone;

    @Column(length = 500)
    private String imageUrl;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "citizen_id", nullable = false)
    private UserAccount citizen;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "department_id")
    private Department department;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "assigned_officer_id")
    private UserAccount assignedOfficer;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "assigned_field_worker_id")
    private UserAccount assignedFieldWorker;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "master_complaint_id")
    private Complaint masterComplaint;

    @Column(nullable = false)
    private int upvoteCount = 1;

    @Column(nullable = false)
    private int duplicateCount = 0;

    @Column(nullable = false)
    private Instant slaDeadline;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SlaStatus slaStatus = SlaStatus.ON_TRACK;

    @Column(nullable = false)
    private int escalationLevel = 0;

    private Instant escalatedAt;
    private Instant assignedAt;
    private Instant startedAt;
    private Instant resolvedAt;

    @Column(length = 32)
    private String imagePhash;

    @Column(nullable = false)
    private boolean slaPaused = false;

    @Column(length = 300)
    private String slaPauseReason;

    private Instant slaPausedAt;

    @Column(length = 1500)
    private String resolutionNotes;

    @Column(length = 500)
    private String resolutionImageUrl;

    private Double fieldCheckInLat;
    private Double fieldCheckInLng;

    private Integer citizenRating;

    @Column(length = 1000)
    private String citizenFeedback;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    public Complaint() {
    }

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getServiceRequestId() { return serviceRequestId; }
    public void setServiceRequestId(String serviceRequestId) { this.serviceRequestId = serviceRequestId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public ComplaintCategory getCategory() { return category; }
    public void setCategory(ComplaintCategory category) { this.category = category; }
    public Severity getSeverity() { return severity; }
    public void setSeverity(Severity severity) { this.severity = severity; }
    public ComplaintStatus getStatus() { return status; }
    public void setStatus(ComplaintStatus status) { this.status = status; }
    public double getLatitude() { return latitude; }
    public void setLatitude(double latitude) { this.latitude = latitude; }
    public double getLongitude() { return longitude; }
    public void setLongitude(double longitude) { this.longitude = longitude; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public String getWardZone() { return wardZone; }
    public void setWardZone(String wardZone) { this.wardZone = wardZone; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public UserAccount getCitizen() { return citizen; }
    public void setCitizen(UserAccount citizen) { this.citizen = citizen; }
    public Department getDepartment() { return department; }
    public void setDepartment(Department department) { this.department = department; }
    public UserAccount getAssignedOfficer() { return assignedOfficer; }
    public void setAssignedOfficer(UserAccount assignedOfficer) { this.assignedOfficer = assignedOfficer; }
    public UserAccount getAssignedFieldWorker() { return assignedFieldWorker; }
    public void setAssignedFieldWorker(UserAccount assignedFieldWorker) { this.assignedFieldWorker = assignedFieldWorker; }
    public Complaint getMasterComplaint() { return masterComplaint; }
    public void setMasterComplaint(Complaint masterComplaint) { this.masterComplaint = masterComplaint; }
    public int getUpvoteCount() { return upvoteCount; }
    public void setUpvoteCount(int upvoteCount) { this.upvoteCount = upvoteCount; }
    public int getDuplicateCount() { return duplicateCount; }
    public void setDuplicateCount(int duplicateCount) { this.duplicateCount = duplicateCount; }
    public Instant getSlaDeadline() { return slaDeadline; }
    public void setSlaDeadline(Instant slaDeadline) { this.slaDeadline = slaDeadline; }
    public SlaStatus getSlaStatus() { return slaStatus; }
    public void setSlaStatus(SlaStatus slaStatus) { this.slaStatus = slaStatus; }
    public int getEscalationLevel() { return escalationLevel; }
    public void setEscalationLevel(int escalationLevel) { this.escalationLevel = escalationLevel; }
    public Instant getEscalatedAt() { return escalatedAt; }
    public void setEscalatedAt(Instant escalatedAt) { this.escalatedAt = escalatedAt; }
    public Instant getAssignedAt() { return assignedAt; }
    public void setAssignedAt(Instant assignedAt) { this.assignedAt = assignedAt; }
    public Instant getStartedAt() { return startedAt; }
    public void setStartedAt(Instant startedAt) { this.startedAt = startedAt; }
    public Instant getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(Instant resolvedAt) { this.resolvedAt = resolvedAt; }
    public String getResolutionNotes() { return resolutionNotes; }
    public void setResolutionNotes(String resolutionNotes) { this.resolutionNotes = resolutionNotes; }
    public String getResolutionImageUrl() { return resolutionImageUrl; }
    public void setResolutionImageUrl(String resolutionImageUrl) { this.resolutionImageUrl = resolutionImageUrl; }
    public Double getFieldCheckInLat() { return fieldCheckInLat; }
    public void setFieldCheckInLat(Double fieldCheckInLat) { this.fieldCheckInLat = fieldCheckInLat; }
    public Double getFieldCheckInLng() { return fieldCheckInLng; }
    public void setFieldCheckInLng(Double fieldCheckInLng) { this.fieldCheckInLng = fieldCheckInLng; }
    public Integer getCitizenRating() { return citizenRating; }
    public void setCitizenRating(Integer citizenRating) { this.citizenRating = citizenRating; }
    public String getCitizenFeedback() { return citizenFeedback; }
    public void setCitizenFeedback(String citizenFeedback) { this.citizenFeedback = citizenFeedback; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    public String getImagePhash() { return imagePhash; }
    public void setImagePhash(String imagePhash) { this.imagePhash = imagePhash; }
    public boolean isSlaPaused() { return slaPaused; }
    public void setSlaPaused(boolean slaPaused) { this.slaPaused = slaPaused; }
    public String getSlaPauseReason() { return slaPauseReason; }
    public void setSlaPauseReason(String slaPauseReason) { this.slaPauseReason = slaPauseReason; }
    public Instant getSlaPausedAt() { return slaPausedAt; }
    public void setSlaPausedAt(Instant slaPausedAt) { this.slaPausedAt = slaPausedAt; }
}

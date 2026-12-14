package com.civicpulse.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "complaint_timeline_events")
public class ComplaintTimelineEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "complaint_id", nullable = false)
    private Complaint complaint;

    @Column(nullable = false, length = 48)
    private String eventType;

    @Column(nullable = false, length = 120)
    private String actorName;

    @Column(nullable = false, length = 40)
    private String actorRole;

    @Column(nullable = false, length = 600)
    private String message;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    public ComplaintTimelineEvent() {
    }

    public ComplaintTimelineEvent(Complaint complaint, String eventType, String actorName, String actorRole,
            String message) {
        this.complaint = complaint;
        this.eventType = eventType;
        this.actorName = actorName;
        this.actorRole = actorRole;
        this.message = message;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Complaint getComplaint() { return complaint; }
    public void setComplaint(Complaint complaint) { this.complaint = complaint; }
    public String getEventType() { return eventType; }
    public void setEventType(String eventType) { this.eventType = eventType; }
    public String getActorName() { return actorName; }
    public void setActorName(String actorName) { this.actorName = actorName; }
    public String getActorRole() { return actorRole; }
    public void setActorRole(String actorRole) { this.actorRole = actorRole; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}

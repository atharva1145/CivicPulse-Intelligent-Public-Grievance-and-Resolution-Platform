package com.civicpulse.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "complaint_upvotes", uniqueConstraints = {
        @UniqueConstraint(name = "uk_complaint_user_upvote", columnNames = {"complaint_id", "user_id"})
})
public class ComplaintUpvote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "complaint_id", nullable = false)
    private Complaint complaint;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserAccount user;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    public ComplaintUpvote() {
    }

    public ComplaintUpvote(Complaint complaint, UserAccount user) {
        this.complaint = complaint;
        this.user = user;
    }

    public Long getId() { return id; }
    public Complaint getComplaint() { return complaint; }
    public UserAccount getUser() { return user; }
    public Instant getCreatedAt() { return createdAt; }
}

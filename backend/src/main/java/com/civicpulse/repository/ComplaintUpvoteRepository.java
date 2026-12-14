package com.civicpulse.repository;

import com.civicpulse.model.ComplaintUpvote;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ComplaintUpvoteRepository extends JpaRepository<ComplaintUpvote, Long> {
    boolean existsByComplaintIdAndUserId(Long complaintId, Long userId);
}

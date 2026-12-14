package com.civicpulse.repository;

import com.civicpulse.model.ComplaintTimelineEvent;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ComplaintTimelineEventRepository extends JpaRepository<ComplaintTimelineEvent, Long> {
    List<ComplaintTimelineEvent> findByComplaintIdOrderByCreatedAtAsc(Long complaintId);
}

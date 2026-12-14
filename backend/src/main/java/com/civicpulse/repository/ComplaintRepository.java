package com.civicpulse.repository;

import com.civicpulse.model.Complaint;
import com.civicpulse.model.ComplaintCategory;
import com.civicpulse.model.ComplaintStatus;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ComplaintRepository extends JpaRepository<Complaint, Long> {
    Optional<Complaint> findByServiceRequestId(String serviceRequestId);
    List<Complaint> findAllByOrderByCreatedAtDesc();
    List<Complaint> findByCitizenIdOrderByCreatedAtDesc(Long citizenId);
    List<Complaint> findByAssignedFieldWorkerIdOrderBySlaDeadlineAsc(Long workerId);
    List<Complaint> findByAssignedOfficerIdOrderBySlaDeadlineAsc(Long officerId);
    List<Complaint> findByDepartmentIdOrderBySlaDeadlineAsc(Long departmentId);
    List<Complaint> findByStatusIn(Collection<ComplaintStatus> statuses);
    List<Complaint> findByCategoryAndStatusIn(ComplaintCategory category, Collection<ComplaintStatus> statuses);
}

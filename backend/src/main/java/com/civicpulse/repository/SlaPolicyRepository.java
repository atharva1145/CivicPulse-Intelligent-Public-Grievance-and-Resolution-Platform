package com.civicpulse.repository;

import com.civicpulse.model.ComplaintCategory;
import com.civicpulse.model.Severity;
import com.civicpulse.model.SlaPolicy;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SlaPolicyRepository extends JpaRepository<SlaPolicy, Long> {
    Optional<SlaPolicy> findByCategoryAndSeverity(ComplaintCategory category, Severity severity);
}

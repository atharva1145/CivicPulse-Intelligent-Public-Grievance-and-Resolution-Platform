package com.civicpulse.repository;

import com.civicpulse.model.Department;
import com.civicpulse.model.Role;
import com.civicpulse.model.UserAccount;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {
    Optional<UserAccount> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
    List<UserAccount> findByRoleAndDepartmentOrderByActiveTaskCountAsc(Role role, Department department);
    List<UserAccount> findByRoleOrderByActiveTaskCountAsc(Role role);
}

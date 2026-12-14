package com.civicpulse.repository;

import com.civicpulse.model.NotificationMessage;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationMessageRepository extends JpaRepository<NotificationMessage, Long> {
    List<NotificationMessage> findTop50ByOrderByCreatedAtDesc();
    List<NotificationMessage> findTop50ByRecipientUserIdOrderByCreatedAtDesc(Long recipientUserId);
}

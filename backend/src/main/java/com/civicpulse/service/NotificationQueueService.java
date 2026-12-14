package com.civicpulse.service;

import com.civicpulse.model.NotificationMessage;
import com.civicpulse.repository.NotificationMessageRepository;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Service
public class NotificationQueueService {

    private static final Logger log = LoggerFactory.getLogger(NotificationQueueService.class);

    private final NotificationMessageRepository notificationRepo;
    private final ObjectProvider<StringRedisTemplate> redisTemplateProvider;
    private final ObjectProvider<RabbitTemplate> rabbitTemplateProvider;
    private final boolean rabbitEnabled;
    private final List<SseEmitter> sseEmitters = new CopyOnWriteArrayList<>();

    public NotificationQueueService(
            NotificationMessageRepository notificationRepo,
            ObjectProvider<StringRedisTemplate> redisTemplateProvider,
            ObjectProvider<RabbitTemplate> rabbitTemplateProvider,
            @Value("${civicpulse.rabbitmq.enabled:false}") boolean rabbitEnabled) {
        this.notificationRepo = notificationRepo;
        this.redisTemplateProvider = redisTemplateProvider;
        this.rabbitTemplateProvider = rabbitTemplateProvider;
        this.rabbitEnabled = rabbitEnabled;
    }

    public SseEmitter subscribe() {
        SseEmitter emitter = new SseEmitter(0L);
        sseEmitters.add(emitter);
        emitter.onCompletion(() -> sseEmitters.remove(emitter));
        emitter.onTimeout(() -> sseEmitters.remove(emitter));
        emitter.onError(e -> sseEmitters.remove(emitter));
        try {
            emitter.send(SseEmitter.event().name("connected").data(Map.of("status", "subscribed")));
        } catch (IOException ex) {
            sseEmitters.remove(emitter);
        }
        return emitter;
    }

    @Async
    public void publishEvent(
            Long recipientUserId,
            String recipientEmail,
            String channel,
            String eventType,
            String queueTopic,
            String title,
            String body,
            Long complaintId) {
        persistNotification(recipientUserId, recipientEmail, channel, eventType, queueTopic, title, body, complaintId);
    }

    public NotificationMessage publishEventSync(
            Long recipientUserId,
            String recipientEmail,
            String channel,
            String eventType,
            String queueTopic,
            String title,
            String body,
            Long complaintId) {
        return persistNotification(recipientUserId, recipientEmail, channel, eventType, queueTopic, title, body, complaintId);
    }

    private NotificationMessage persistNotification(
            Long recipientUserId,
            String recipientEmail,
            String channel,
            String eventType,
            String queueTopic,
            String title,
            String body,
            Long complaintId) {
        NotificationMessage msg = new NotificationMessage();
        msg.setRecipientUserId(recipientUserId);
        msg.setRecipientEmail(recipientEmail);
        msg.setChannel(channel);
        msg.setEventType(eventType);
        msg.setQueueTopic(queueTopic);
        msg.setTitle(title);
        msg.setBody(body);
        msg.setComplaintId(complaintId);
        NotificationMessage saved = notificationRepo.save(msg);

        // Invalidate cached analytics summary when Redis is active (prod profile)
        try {
            StringRedisTemplate redis = redisTemplateProvider.getIfAvailable();
            if (redis != null) {
                redis.delete("civicpulse:analytics:summary");
            }
        } catch (Exception ex) {
            log.debug("Redis cache invalidation skipped: {}", ex.getMessage());
        }

        // Publish to RabbitMQ topic exchange when enabled in prod profile
        if (rabbitEnabled) {
            try {
                RabbitTemplate rabbit = rabbitTemplateProvider.getIfAvailable();
                if (rabbit != null) {
                    rabbit.convertAndSend("civicpulse.events", queueTopic, Map.of(
                            "id", saved.getId(),
                            "eventType", eventType,
                            "title", title,
                            "body", body,
                            "complaintId", complaintId != null ? complaintId : 0L
                    ));
                }
            } catch (Exception ex) {
                log.debug("RabbitMQ publish skipped: {}", ex.getMessage());
            }
        }

        // Broadcast live over SSE to connected web clients
        broadcastSse(saved);

        log.info("[MQ:{}] [{}] {} -> {}", queueTopic, channel, title, recipientEmail);
        return saved;
    }

    private void broadcastSse(NotificationMessage msg) {
        for (SseEmitter emitter : sseEmitters) {
            try {
                emitter.send(SseEmitter.event()
                        .name("civic-event")
                        .data(Map.of(
                                "id", msg.getId(),
                                "eventType", msg.getEventType(),
                                "queueTopic", msg.getQueueTopic(),
                                "channel", msg.getChannel(),
                                "title", msg.getTitle(),
                                "body", msg.getBody(),
                                "complaintId", msg.getComplaintId() != null ? msg.getComplaintId() : 0L,
                                "createdAt", msg.getCreatedAt().toString()
                        )));
            } catch (Exception ex) {
                sseEmitters.remove(emitter);
            }
        }
    }

    public List<NotificationMessage> listRecent(Long userId) {
        if (userId != null) {
            return notificationRepo.findTop50ByRecipientUserIdOrderByCreatedAtDesc(userId);
        }
        return notificationRepo.findTop50ByOrderByCreatedAtDesc();
    }
}

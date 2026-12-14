package com.civicpulse.config;

import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(name = "civicpulse.rabbitmq.enabled", havingValue = "true")
public class RabbitMqConfig {

    private static final Logger log = LoggerFactory.getLogger(RabbitMqConfig.class);

    public static final String EXCHANGE_NAME = "civicpulse.events";
    public static final String QUEUE_NAME = "civicpulse.notifications.queue";

    @Bean
    public TopicExchange civicPulseExchange() {
        return new TopicExchange(EXCHANGE_NAME, true, false);
    }

    @Bean
    public Queue civicPulseNotificationsQueue() {
        return new Queue(QUEUE_NAME, true);
    }

    @Bean
    public Binding civicPulseBinding(Queue civicPulseNotificationsQueue, TopicExchange civicPulseExchange) {
        return BindingBuilder.bind(civicPulseNotificationsQueue).to(civicPulseExchange).with("civicpulse.#");
    }

    @RabbitListener(queues = QUEUE_NAME)
    public void onDomainEvent(Map<String, Object> payload) {
        log.info("[RabbitMQ Consumer] Delivered notification dispatch payload: {}", payload);
    }
}

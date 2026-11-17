package com.financetracker.cardservice.producer;

import com.financetracker.cardservice.dto.CardAlertEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class CardAlertProducer {
    private static final Logger log = LoggerFactory.getLogger(CardAlertProducer.class);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final String alertTopic;

    public CardAlertProducer(
            KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper,
            @Value("${topics.card-alerts:finance.cards.alerts}") String alertTopic) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.alertTopic = alertTopic;
    }

    public void sendAlert(CardAlertEvent alert) {
        try {
            String json = objectMapper.writeValueAsString(alert);
            kafkaTemplate.send(alertTopic, alert.userId().toString(), json);
            log.info("📢 Published CardAlert [{}]: {}", alert.alertType(), alert.message());
        } catch (Exception e) {
            log.error("Failed to serialize card alert", e);
        }
    }
}
package com.financetracker.cardservice.producer;

import com.financetracker.cardservice.dto.CreditCardMirrorAcknowledgedEvent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class CreditCardMirrorProducer {
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final String acknowledgmentTopic;

    public CreditCardMirrorProducer(
            KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper,
            @Value("${topics.credit-card-sync-acknowledged:finance.cards.sync-acknowledged}")
            String acknowledgmentTopic) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.acknowledgmentTopic = acknowledgmentTopic;
    }

    public void sendAcknowledgment(CreditCardMirrorAcknowledgedEvent event)
            throws Exception {
        String payload = objectMapper.writeValueAsString(event);
        kafkaTemplate.send(acknowledgmentTopic, event.cardId().toString(), payload).get();
    }
}

package com.financetracker.cardservice.consumer;

import tools.jackson.core.JacksonException;
import com.financetracker.cardservice.dto.TransactionCreatedEvent;
import com.financetracker.cardservice.dto.TransactionDeletedEvent;
import com.financetracker.cardservice.service.CardService;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class TransactionEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(TransactionEventConsumer.class);

    private final CardService cardService;
    private final ObjectMapper objectMapper;

    public TransactionEventConsumer(CardService cardService, ObjectMapper objectMapper) {
        this.cardService = cardService;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(
            topics = "${topics.transaction-created}",
            groupId = "card-service-group"
    )
    public void onTransactionCreated(
            ConsumerRecord<String, String> record,
            Acknowledgment acknowledgment) {

        log.info("📨 Received [{}] offset={}", record.topic(), record.offset());

        try {
            var event = objectMapper.readValue(record.value(), TransactionCreatedEvent.class);
            cardService.processTransactionCreated(event);
            acknowledgment.acknowledge();
            log.info("✅ Processed card consumption for Transaction: {}", event.transactionId());
        } catch (JacksonException e) {
            log.error("❌ Failed to deserialize event: {}", record.value(), e);
            acknowledgment.acknowledge();
        }
    }

    @KafkaListener(
            topics = "${topics.transaction-deleted}",
            groupId = "card-service-group"
    )
    public void onTransactionDeleted(
            ConsumerRecord<String, String> record,
            Acknowledgment acknowledgment) {

        try {
            var event = objectMapper.readValue(record.value(), TransactionDeletedEvent.class);
            cardService.processTransactionDeleted(event);
            acknowledgment.acknowledge();
        } catch (JacksonException e) {
            log.error("Failed to deserialize deleted event", e);
            acknowledgment.acknowledge();
        }
    }
}

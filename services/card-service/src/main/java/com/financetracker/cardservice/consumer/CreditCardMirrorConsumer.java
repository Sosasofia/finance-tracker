package com.financetracker.cardservice.consumer;

import com.financetracker.cardservice.dto.CreditCardMirrorAcknowledgedEvent;
import com.financetracker.cardservice.dto.CreditCardMirrorRequestedEvent;
import com.financetracker.cardservice.producer.CreditCardMirrorProducer;
import com.financetracker.cardservice.service.CardService;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.UUID;

@Component
public class CreditCardMirrorConsumer {
    private static final Logger log = LoggerFactory.getLogger(CreditCardMirrorConsumer.class);

    private final CardService cardService;
    private final CreditCardMirrorProducer producer;
    private final ObjectMapper objectMapper;

    public CreditCardMirrorConsumer(
            CardService cardService,
            CreditCardMirrorProducer producer,
            ObjectMapper objectMapper) {
        this.cardService = cardService;
        this.producer = producer;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(
            topics = "${topics.credit-card-sync-requested:finance.cards.sync-requested}",
            groupId = "${spring.kafka.consumer.group-id:card-service-group}"
    )
    public void onMirrorRequested(
            ConsumerRecord<String, String> record,
            Acknowledgment acknowledgment) {
        final CreditCardMirrorRequestedEvent event;
        try {
            event = objectMapper.readValue(record.value(), CreditCardMirrorRequestedEvent.class);
        } catch (JacksonException exception) {
            log.error("Unable to deserialize credit-card mirror event at offset {}.", record.offset(), exception);
            acknowledgment.acknowledge();
            return;
        }

        try {
            cardService.mirrorCanonicalCard(event);
            producer.sendAcknowledgment(new CreditCardMirrorAcknowledgedEvent(
                    event.eventId(), Instant.now(), event.cardId(), true, null));
            acknowledgment.acknowledge();
        } catch (Exception exception) {
            log.error("Failed to mirror credit card {}.", event.cardId(), exception);
            try {
                producer.sendAcknowledgment(new CreditCardMirrorAcknowledgedEvent(
                        event.eventId(),
                        Instant.now(),
                        event.cardId(),
                        false,
                        exception.getMessage()));
            } catch (Exception acknowledgmentException) {
                exception.addSuppressed(acknowledgmentException);
            }
            throw new IllegalStateException("Credit-card mirror will be retried.", exception);
        }
    }
}

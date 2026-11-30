package com.financetracker.cardservice.consumer;

import com.financetracker.cardservice.dto.TransactionCreatedEvent;
import com.financetracker.cardservice.dto.TransactionDeletedEvent;
import com.financetracker.cardservice.service.CardService;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.support.Acknowledgment;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransactionEventConsumerTest {
    @Mock
    private CardService cardService;

    @Mock
    private Acknowledgment acknowledgment;

    private TransactionEventConsumer consumer;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        consumer = new TransactionEventConsumer(cardService, objectMapper);
    }

    // 1. onTransactionCreated - Valid JSON
    @Test
    @DisplayName("onTransactionCreated debe deserializar el evento, procesarlo y hacer ack")
    void shouldProcessAndAckValidTransactionCreatedEvent() {
        UUID txId = UUID.randomUUID();
        TransactionCreatedEvent event = new TransactionCreatedEvent(
                UUID.randomUUID(), null, "finance.transactions.created",
                txId, UUID.randomUUID(), BigDecimal.valueOf(15000), "ARS",
                "Expense", "Supermercado", "2026-11-21", "Food",
                true, UUID.randomUUID(), 1
        );
        String json = objectMapper.writeValueAsString(event);
        ConsumerRecord<String, String> record = new ConsumerRecord<>("finance.transactions.created", 0, 1L, "key", json);

        consumer.onTransactionCreated(record, acknowledgment);

        verify(cardService).processTransactionCreated(argThat(e -> e.transactionId().equals(txId)));
        verify(acknowledgment).acknowledge();
    }

    @Test
    @DisplayName("onTransactionCreated debe hacer ack y no llamar al servicio si el JSON es inválido")
    void shouldAckAndSkipServiceWhenCreatedEventJsonIsInvalid() {
        ConsumerRecord<String, String> record = new ConsumerRecord<>("finance.transactions.created", 0, 1L, "key", "{invalid-json");

        consumer.onTransactionCreated(record, acknowledgment);

        verifyNoInteractions(cardService);
        verify(acknowledgment).acknowledge();
    }

    // 2. onTransactionCreated - Servive Failure - no ack
    @Test
    @DisplayName("onTransactionCreated no debe hacer ack si el servicio lanza una excepción")
    void shouldNotAckWhenServiceThrowsException() {
        TransactionCreatedEvent event = new TransactionCreatedEvent(
                UUID.randomUUID(), null, "finance.transactions.created",
                UUID.randomUUID(), UUID.randomUUID(), BigDecimal.valueOf(15000), "ARS",
                "Expense", "Supermercado", "2026-11-21", "Food",
                true, UUID.randomUUID(), 1
        );
        ConsumerRecord<String, String> record = new ConsumerRecord<>(
                "finance.transactions.created", 0, 1L, "key", objectMapper.writeValueAsString(event)
        );
        doThrow(new RuntimeException("DB down")).when(cardService).processTransactionCreated(any());

        assertThrows(RuntimeException.class, () -> consumer.onTransactionCreated(record, acknowledgment));
        verify(acknowledgment, never()).acknowledge();
    }

    // 3. onTransactionDeleted - Valid & Invalid JSON
    @Test
    @DisplayName("onTransactionDeleted debe deserializar el evento, procesarlo y hacer ack")
    void shouldProcessAndAckValidTransactionDeletedEvent() {
        UUID txId = UUID.randomUUID();
        TransactionDeletedEvent event = new TransactionDeletedEvent(
                UUID.randomUUID(), Instant.now(), "finance.transactions.deleted", txId, UUID.randomUUID()
        );
        ConsumerRecord<String, String> record = new ConsumerRecord<>(
                "finance.transactions.deleted", 0, 2L, "key", objectMapper.writeValueAsString(event)
        );

        consumer.onTransactionDeleted(record, acknowledgment);

        verify(cardService).processTransactionDeleted(argThat(e -> e.transactionId().equals(txId)));
        verify(acknowledgment).acknowledge();
    }

    @Test
    @DisplayName("onTransactionDeleted debe hacer ack y no llamar al servicio si el JSON es inválido")
    void shouldAckAndSkipServiceWhenDeletedEventJsonIsInvalid() {
        ConsumerRecord<String, String> record = new ConsumerRecord<>("finance.transactions.deleted", 0, 2L, "key", "not-json");

        consumer.onTransactionDeleted(record, acknowledgment);

        verifyNoInteractions(cardService);
        verify(acknowledgment).acknowledge();
    }
}
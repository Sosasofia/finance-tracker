package com.financetracker.cardservice.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TransactionCreatedEvent(
        UUID eventId,
        Instant occurredOn,
        String eventType,
        UUID transactionId,
        UUID userId,
        BigDecimal amount,
        String currency,
        String type, // "Income" | "Expense"
        String name,
        String date,
        String categoryName,
        Boolean isCreditCardPurchase,
        UUID creditCardId,
        Integer installments
) {}
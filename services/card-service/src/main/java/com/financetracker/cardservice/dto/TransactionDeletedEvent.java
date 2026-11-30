package com.financetracker.cardservice.dto;

import java.time.Instant;
import java.util.UUID;

public record TransactionDeletedEvent(
        UUID eventId,
        Instant occurredOn,
        String eventType,
        UUID transactionId,
        UUID userId
) {}
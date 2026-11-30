package com.financetracker.cardservice.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record CreditCardMirrorRequestedEvent(
        UUID eventId,
        Instant occurredOn,
        String eventType,
        UUID cardId,
        UUID userId,
        String bankName,
        String network,
        String alias,
        String lastFourDigits,
        BigDecimal creditLimit,
        Integer closingDay,
        Integer dueDay
) {}

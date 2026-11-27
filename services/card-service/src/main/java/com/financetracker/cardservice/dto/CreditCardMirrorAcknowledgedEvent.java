package com.financetracker.cardservice.dto;

import java.time.Instant;
import java.util.UUID;

public record CreditCardMirrorAcknowledgedEvent(
        UUID eventId,
        Instant occurredOn,
        UUID cardId,
        boolean succeeded,
        String error
) {}

package com.financetracker.cardservice.dto;

import java.time.Instant;
import java.util.UUID;

public record CardAlertEvent(
        UUID alertId,
        UUID userId,
        UUID creditCardId,
        String alertType,
        String message,
        Instant occurredOn
) {}

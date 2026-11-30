package com.financetracker.cardservice.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record UpcomingDeadlineResponse(
        UUID creditCardId,
        String bankName,
        String lastFourDigits,
        String type, // "CIERRE" | "VENCIMIENTO"
        LocalDate date,
        BigDecimal totalAmount
) {}

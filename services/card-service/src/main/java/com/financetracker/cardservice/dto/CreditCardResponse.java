package com.financetracker.cardservice.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record CreditCardResponse(
        UUID id,
        String bankName,
        String network,
        String alias,
        String lastFourDigits,
        BigDecimal creditLimit,
        boolean isActive,
        CreditCardStatementDto currentStatement
) {};

;
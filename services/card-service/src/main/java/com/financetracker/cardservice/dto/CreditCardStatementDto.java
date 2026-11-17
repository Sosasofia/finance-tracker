package com.financetracker.cardservice.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record CreditCardStatementDto(
        UUID id,
        BigDecimal totalAmount,
        BigDecimal minimumPayment,
        LocalDate closingDate,
        LocalDate dueDate,
        String status
) {}

package com.financetracker.cardservice.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record UpdateStatementRequest(
        BigDecimal totalAmount,
        BigDecimal minimumPayment,
        LocalDate closingDate,
        LocalDate dueDate
) {}
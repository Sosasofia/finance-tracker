package com.financetracker.cardservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateCardRequest(
        @NotBlank String bankName,
        @NotBlank String network,
        String alias,
        @NotBlank @Size(min = 4, max = 4) String lastFourDigits,
        BigDecimal creditLimit,
        Integer closingDay,
        Integer dueDay
) {}
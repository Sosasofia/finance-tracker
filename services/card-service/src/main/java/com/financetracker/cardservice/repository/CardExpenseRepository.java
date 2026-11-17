package com.financetracker.cardservice.repository;

import com.financetracker.cardservice.domain.CardExpense;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface CardExpenseRepository extends JpaRepository<CardExpense, UUID> {
    Optional<CardExpense> findByTransactionId(UUID transactionId);
    void deleteByTransactionId(UUID transactionId);
}
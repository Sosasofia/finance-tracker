package com.financetracker.cardservice.repository;

import com.financetracker.cardservice.domain.CreditCardStatement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface CreditCardStatementRepository extends JpaRepository<CreditCardStatement, UUID> {
    Optional<CreditCardStatement> findByCreditCardIdAndStatus(UUID creditCardId, String status);
    Optional<CreditCardStatement> findByCreditCardIdAndYearAndMonth(UUID creditCardId, int year, int month);
    List<CreditCardStatement> findByCreditCardIdOrderByYearDescMonthDesc(UUID creditCardId);
}

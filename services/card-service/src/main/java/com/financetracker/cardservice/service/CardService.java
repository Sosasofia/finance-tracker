package com.financetracker.cardservice.service;

import com.financetracker.cardservice.domain.CardExpense;
import com.financetracker.cardservice.domain.CreditCard;
import com.financetracker.cardservice.domain.CreditCardStatement;
import com.financetracker.cardservice.dto.*;
import com.financetracker.cardservice.producer.CardAlertProducer;
import com.financetracker.cardservice.repository.CardExpenseRepository;
import com.financetracker.cardservice.repository.CreditCardRepository;
import com.financetracker.cardservice.repository.CreditCardStatementRepository;
import jakarta.transaction.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class CardService {

    private static final Logger log = LoggerFactory.getLogger(CardService.class);

    private final CreditCardRepository cardRepository;
    private final CreditCardStatementRepository statementRepository;
    private final CardExpenseRepository expenseRepository;
    private final CardAlertProducer alertProducer;

    public CardService(CreditCardRepository cardRepository,
                       CreditCardStatementRepository statementRepository,
                       CardExpenseRepository expenseRepository,
                       CardAlertProducer alertProducer) {
        this.cardRepository = cardRepository;
        this.statementRepository = statementRepository;
        this.expenseRepository = expenseRepository;
        this.alertProducer = alertProducer;
    }

    @Transactional
    public CreditCard mirrorCanonicalCard(CreditCardMirrorRequestedEvent event) {
        CreditCard card = cardRepository.findById(event.cardId()).orElse(null);
        boolean isNew = card == null;

        if (isNew) {
            card = new CreditCard(
                    event.cardId(),
                    event.userId(),
                    event.bankName(),
                    event.network(),
                    event.alias(),
                    event.lastFourDigits(),
                    event.creditLimit(),
                    event.closingDay(),
                    event.dueDay());
        } else {
            if (!card.getUserId().equals(event.userId())) {
                throw new IllegalStateException("Card ID is already associated with a different user.");
            }
            card.updateFromCanonical(
                    event.bankName(),
                    event.network(),
                    event.alias(),
                    event.lastFourDigits(),
                    event.creditLimit(),
                    event.closingDay(),
                    event.dueDay());
        }

        CreditCard saved = cardRepository.save(card);
        if (isNew) {
            LocalDate now = LocalDate.now();
            LocalDate closing = event.closingDay() != null
                    ? now.withDayOfMonth(Math.min(event.closingDay(), now.lengthOfMonth()))
                    : now.plusDays(20);
            LocalDate due = event.dueDay() != null
                    ? now.plusMonths(1).withDayOfMonth(Math.min(event.dueDay(), now.plusMonths(1).lengthOfMonth()))
                    : closing.plusDays(15);
            statementRepository.save(new CreditCardStatement(saved, now.getYear(), now.getMonthValue(), closing, due));
        }

        return saved;
    }

    public List<CreditCardResponse> getUserCards(UUID userId) {
        return cardRepository.findByUserIdAndActiveTrue(userId).stream().map(card -> {
            Optional<CreditCardStatement> activeStatement = statementRepository.findByCreditCardIdAndStatus(card.getId(), "OPEN");
            CreditCardStatementDto stmtDto = activeStatement.map(s -> new CreditCardStatementDto(
                    s.getId(), s.getTotalAmount(), s.getMinimumPayment(), s.getClosingDate(), s.getDueDate(), s.getStatus()
            )).orElse(null);

            return new CreditCardResponse(
                    card.getId(), card.getBankName(), card.getNetwork(), card.getAlias(),
                    card.getLastFourDigits(), card.getCreditLimit(), card.isActive(), stmtDto
            );
        }).toList();
    }

    @Transactional
    public void updateStatement(UUID cardId, UpdateStatementRequest req, UUID userId) {
        CreditCard card = cardRepository.findByIdAndUserId(cardId, userId)
                .orElseThrow(() -> new IllegalArgumentException("Card not found"));

        CreditCardStatement statement = statementRepository.findByCreditCardIdAndStatus(card.getId(), "OPEN")
                .orElseGet(() -> {
                    LocalDate now = LocalDate.now();
                    return new CreditCardStatement(card, now.getYear(), now.getMonthValue(), req.closingDate(), req.dueDate());
                });

        statement.updateStatementDetails(req.totalAmount(), req.minimumPayment(), req.closingDate(), req.dueDate());
        statementRepository.save(statement);
        log.info("📑 Statement updated for card {}: total=${}", cardId, statement.getTotalAmount());
    }

    @Transactional
    public void processTransactionCreated(TransactionCreatedEvent event) {
        if (!Boolean.TRUE.equals(event.isCreditCardPurchase()) && !"Expense".equalsIgnoreCase(event.type())) {
            return; // No es compra con tarjeta
        }

        // Resolve the explicitly selected card within the event user's scope.
        CreditCard card;
        if (event.creditCardId() != null) {
            card = cardRepository.findByIdAndUserId(event.creditCardId(), event.userId()).orElse(null);
        } else {
            log.warn("Transaction {} is a card purchase without a credit card id for user {}",
                    event.transactionId(), event.userId());
            return;
        }

        if (card == null) {
            log.warn("⚠️ Transaction {} marked as card purchase, but no active card found for user {}", event.transactionId(), event.userId());
            return;
        }

        LocalDate txDate = LocalDate.now();
        if (event.date() != null && !event.date().isBlank()) {
            try {
                txDate = LocalDate.parse(event.date().substring(0, 10));
            } catch (Exception ignored) {}
        }

        // Obtener o crear resumen abierto
        final LocalDate purchaseDate = txDate;
        CreditCardStatement statement = statementRepository.findByCreditCardIdAndStatus(card.getId(), "OPEN")
                .orElseGet(() -> new CreditCardStatement(card, purchaseDate.getYear(), purchaseDate.getMonthValue(), purchaseDate.plusDays(20), purchaseDate.plusDays(35)));

        CardExpense expense = new CardExpense(
                statement,
                event.transactionId(),
                event.name() != null ? event.name() : "Compra TC",
                event.amount(),
                event.installments() != null ? event.installments() : 1,
                purchaseDate
        );

        statement.addExpense(expense);
        expenseRepository.save(expense);
        statementRepository.save(statement);

        log.info("💳 Expense assigned to card {} (**** {}) | Statement total: ${}",
                card.getBankName(), card.getLastFourDigits(), statement.getTotalAmount());

        // Verificar límite para emitir alerta si supera el 80%
        if (card.getCreditLimit().compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal threshold = card.getCreditLimit().multiply(BigDecimal.valueOf(0.8));
            if (statement.getTotalAmount().compareTo(threshold) >= 0) {
                alertProducer.sendAlert(new CardAlertEvent(
                        UUID.randomUUID(),
                        card.getUserId(),
                        card.getId(),
                        "LIMIT_WARNING",
                        "Tu tarjeta " + card.getBankName() + " (**** " + card.getLastFourDigits() + ") ha superado el 80% de su límite asignado.",
                        Instant.now()
                ));
            }
        }
    }

    @Transactional
    public void processTransactionDeleted(TransactionDeletedEvent event) {
        expenseRepository.findByTransactionId(event.transactionId()).ifPresent(expense -> {
            CreditCardStatement statement = expense.getStatement();
            statement.removeExpense(expense);
            expenseRepository.delete(expense);
            statementRepository.save(statement);
            log.info("↩️ Reverted card expense for transaction {}. New statement total: ${}",
                    event.transactionId(), statement.getTotalAmount());
        });
    }

    public List<UpcomingDeadlineResponse> getUpcomingDeadlines(UUID userId) {
        List<UpcomingDeadlineResponse> list = new ArrayList<>();
        LocalDate now = LocalDate.now();

        for (CreditCard card : cardRepository.findByUserIdAndActiveTrue(userId)) {
            statementRepository.findByCreditCardIdAndStatus(card.getId(), "OPEN").ifPresent(stmt -> {
                if (stmt.getClosingDate() != null && !stmt.getClosingDate().isBefore(now)) {
                    list.add(new UpcomingDeadlineResponse(
                            card.getId(), card.getBankName(), card.getLastFourDigits(),
                            "CIERRE", stmt.getClosingDate(), stmt.getTotalAmount()
                    ));
                }
                if (stmt.getDueDate() != null && !stmt.getDueDate().isBefore(now)) {
                    list.add(new UpcomingDeadlineResponse(
                            card.getId(), card.getBankName(), card.getLastFourDigits(),
                            "VENCIMIENTO", stmt.getDueDate(), stmt.getTotalAmount()
                    ));
                }
            });
        }

        list.sort((a, b) -> a.date().compareTo(b.date()));
        return list;
    }
}
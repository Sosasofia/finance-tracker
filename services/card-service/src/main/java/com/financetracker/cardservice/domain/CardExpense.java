package com.financetracker.cardservice.domain;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "card_expenses")
public class CardExpense {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "statement_id", nullable = false)
    private CreditCardStatement statement;

    @Column(name = "transaction_id", nullable = false)
    private UUID transactionId;

    @Column(nullable = false, length = 150)
    private String description;

    @Column(precision = 18, scale = 2, nullable = false)
    private BigDecimal amount;

    private Integer installments = 1;

    @Column(name = "purchase_date", nullable = false)
    private LocalDate purchaseDate;

    protected CardExpense() {}

    public CardExpense(CreditCardStatement statement, UUID transactionId, String description,
                       BigDecimal amount, Integer installments, LocalDate purchaseDate) {
        this.statement = statement;
        this.transactionId = transactionId;
        this.description = description;
        this.amount = amount;
        this.installments = installments != null ? installments : 1;
        this.purchaseDate = purchaseDate;
    }

    // Getters
    public UUID getId() { return id; }
    public CreditCardStatement getStatement() { return statement; }
    public UUID getTransactionId() { return transactionId; }
    public String getDescription() { return description; }
    public BigDecimal getAmount() { return amount; }
    public Integer getInstallments() { return installments; }
    public LocalDate getPurchaseDate() { return purchaseDate; }
}
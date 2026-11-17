package com.financetracker.cardservice.domain;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "credit_card_statements")
public class CreditCardStatement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "credit_card_id", nullable = false)
    private CreditCard creditCard;

    @Column(name = "year_period", nullable = false)
    private int year;

    @Column(name = "month_period", nullable = false)
    private int month;

    @Column(name = "total_amount", precision = 18, scale = 2, nullable = false)
    private BigDecimal totalAmount = BigDecimal.ZERO;

    @Column(name = "minimum_payment", precision = 18, scale = 2)
    private BigDecimal minimumPayment = BigDecimal.ZERO;

    @Column(name = "closing_date")
    private LocalDate closingDate;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Column(nullable = false, length = 20)
    private String status = "OPEN"; // OPEN | CLOSED | PAID

    @Column(name = "updated_at")
    private Instant updatedAt = Instant.now();

    @OneToMany(mappedBy = "statement", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<CardExpense> expenses = new ArrayList<>();

    protected CreditCardStatement() {}

    public CreditCardStatement(CreditCard creditCard, int year, int month, LocalDate closingDate, LocalDate dueDate) {
        this.creditCard = creditCard;
        this.year = year;
        this.month = month;
        this.closingDate = closingDate;
        this.dueDate = dueDate;
        this.totalAmount = BigDecimal.ZERO;
        this.minimumPayment = BigDecimal.ZERO;
        this.status = "OPEN";
        this.updatedAt = Instant.now();
    }

    public void addExpense(CardExpense expense) {
        expenses.add(expense);
        this.totalAmount = this.totalAmount.add(expense.getAmount());
        this.updatedAt = Instant.now();
    }

    public void removeExpense(CardExpense expense) {
        expenses.remove(expense);
        this.totalAmount = this.totalAmount.subtract(expense.getAmount());
        this.updatedAt = Instant.now();
    }

    public void updateStatementDetails(BigDecimal total, BigDecimal minPayment, LocalDate closing, LocalDate due) {
        if (total != null) this.totalAmount = total;
        if (minPayment != null) this.minimumPayment = minPayment;
        if (closing != null) this.closingDate = closing;
        if (due != null) this.dueDate = due;
        this.updatedAt = Instant.now();
    }

    // Getters
    public UUID getId() { return id; }
    public CreditCard getCreditCard() { return creditCard; }
    public int getYear() { return year; }
    public int getMonth() { return month; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public BigDecimal getMinimumPayment() { return minimumPayment; }
    public LocalDate getClosingDate() { return closingDate; }
    public LocalDate getDueDate() { return dueDate; }
    public String getStatus() { return status; }
    public Instant getUpdatedAt() { return updatedAt; }
    public List<CardExpense> getExpenses() { return expenses; }
}
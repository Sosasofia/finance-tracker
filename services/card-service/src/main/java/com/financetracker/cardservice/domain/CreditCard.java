package com.financetracker.cardservice.domain;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "credit_cards")
public class CreditCard {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "bank_name", nullable = false, length = 100)
    private String bankName;

    @Column(nullable = false, length = 30)
    private String network; // Visa, Mastercard, Amex

    @Column(length = 60)
    private String alias;

    @Column(name = "last_four_digits", nullable = false, length = 4)
    private String lastFourDigits;

    @Column(name = "credit_limit", precision = 18, scale = 2)
    private BigDecimal creditLimit = BigDecimal.ZERO;

    @Column(name = "closing_day")
    private Integer closingDay;

    @Column(name = "due_day")
    private Integer dueDay;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @OneToMany(mappedBy = "creditCard", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<CreditCardStatement> statements = new ArrayList<>();

    protected CreditCard() {}

    public CreditCard(UUID userId, String bankName, String network, String alias,
                      String lastFourDigits, BigDecimal creditLimit, Integer closingDay, Integer dueDay) {
        this.userId = userId;
        this.bankName = bankName;
        this.network = network;
        this.alias = alias;
        this.lastFourDigits = lastFourDigits;
        this.creditLimit = creditLimit != null ? creditLimit : BigDecimal.ZERO;
        this.closingDay = closingDay;
        this.dueDay = dueDay;
        this.active = true;
        this.createdAt = Instant.now();
    }

    public CreditCard(UUID id, UUID userId, String bankName, String network, String alias,
                      String lastFourDigits, BigDecimal creditLimit, Integer closingDay, Integer dueDay) {
        this.id = id;
        this.userId = userId;
        this.bankName = bankName;
        this.network = network;
        this.alias = alias;
        this.lastFourDigits = lastFourDigits;
        this.creditLimit = creditLimit != null ? creditLimit : BigDecimal.ZERO;
        this.closingDay = closingDay;
        this.dueDay = dueDay;
        this.active = true;
        this.createdAt = Instant.now();
    }

    public void updateFromCanonical(String bankName, String network, String alias,
                                    String lastFourDigits, BigDecimal creditLimit,
                                    Integer closingDay, Integer dueDay) {
        this.bankName = bankName;
        this.network = network;
        this.alias = alias;
        this.lastFourDigits = lastFourDigits;
        this.creditLimit = creditLimit != null ? creditLimit : BigDecimal.ZERO;
        this.closingDay = closingDay;
        this.dueDay = dueDay;
        this.active = true;
    }

    // Getters y Setters
    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public String getBankName() { return bankName; }
    public String getNetwork() { return network; }
    public String getAlias() { return alias; }
    public String getLastFourDigits() { return lastFourDigits; }
    public BigDecimal getCreditLimit() { return creditLimit; }
    public Integer getClosingDay() { return closingDay; }
    public Integer getDueDay() { return dueDay; }
    public boolean isActive() { return active; }
    public void deactivate() { this.active = false; }
    public Instant getCreatedAt() { return createdAt; }
    public List<CreditCardStatement> getStatements() { return statements; }
}
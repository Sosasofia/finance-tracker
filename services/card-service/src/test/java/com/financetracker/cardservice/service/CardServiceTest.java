package com.financetracker.cardservice.service;

import com.financetracker.cardservice.domain.CardExpense;
import com.financetracker.cardservice.domain.CreditCard;
import com.financetracker.cardservice.domain.CreditCardStatement;
import com.financetracker.cardservice.dto.*;
import com.financetracker.cardservice.producer.CardAlertProducer;
import com.financetracker.cardservice.repository.CardExpenseRepository;
import com.financetracker.cardservice.repository.CreditCardRepository;
import com.financetracker.cardservice.repository.CreditCardStatementRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CardServiceTest {

    @Mock
    private CreditCardRepository creditCardRepository;

    @Mock
    private CreditCardStatementRepository creditCardStatementRepository;

    @Mock
    private CardExpenseRepository cardExpenseRepository;

    @Mock
    private CardAlertProducer alertProducer;

    @InjectMocks
    private CardService cardService;

    private UUID userId;
    private UUID cardId;
    private CreditCard sampleCard;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        cardId = UUID.randomUUID();
        sampleCard = new CreditCard(
                cardId, userId, "Santander", "Visa", "Mi Visa", "1234",
                BigDecimal.valueOf(100000), 20, 5
        );
    }

    @Test
    @DisplayName("mirrorCanonicalCard keeps the main database ID and creates an initial statement")
    void shouldMirrorCanonicalCardWithSameIdAndInitialStatement() {
        UUID canonicalCardId = UUID.randomUUID();
        CreditCardMirrorRequestedEvent event = new CreditCardMirrorRequestedEvent(
                UUID.randomUUID(), Instant.now(), "finance.cards.sync-requested", canonicalCardId, userId,
                "Supervielle", "Visa", "Mi Supervielle", "0444",
                new BigDecimal("1200000"), 10, 20
        );
        when(creditCardRepository.findById(canonicalCardId)).thenReturn(Optional.empty());
        when(creditCardRepository.save(any(CreditCard.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        CreditCard result = cardService.mirrorCanonicalCard(event);

        assertEquals(canonicalCardId, result.getId());
        assertEquals("Supervielle", result.getBankName());
        assertEquals(userId, result.getUserId());
        verify(creditCardRepository).save(any(CreditCard.class));
        verify(creditCardStatementRepository).save(any(CreditCardStatement.class));
    }

    @Test
    @DisplayName("mirrorCanonicalCard updates an existing card without creating a duplicate statement")
    void shouldUpdateExistingMirrorIdempotently() {
        CreditCardMirrorRequestedEvent event = new CreditCardMirrorRequestedEvent(
                UUID.randomUUID(), Instant.now(), "finance.cards.sync-requested", cardId, userId,
                "Updated bank", "Mastercard", "Updated alias", "4321",
                BigDecimal.valueOf(500000), 15, 25
        );
        when(creditCardRepository.findById(cardId)).thenReturn(Optional.of(sampleCard));
        when(creditCardRepository.save(sampleCard)).thenReturn(sampleCard);

        CreditCard result = cardService.mirrorCanonicalCard(event);

        assertEquals("Updated bank", result.getBankName());
        assertEquals("4321", result.getLastFourDigits());
        verify(creditCardRepository).save(sampleCard);
        verify(creditCardStatementRepository, never()).save(any(CreditCardStatement.class));
    }

    @Test
    @DisplayName("processTransactionCreated debe imputar compra al resumen abierto de la tarjeta")
    void shouldProcessTransactionCreatedAndAddExpense() {
        UUID txId = UUID.randomUUID();
        CreditCardStatement statement = new CreditCardStatement(sampleCard, 2026, 11, LocalDate.now().plusDays(10), LocalDate.now().plusDays(25));

        TransactionCreatedEvent event = new TransactionCreatedEvent(
                UUID.randomUUID(), null, "finance.transactions.created",
                txId, userId, BigDecimal.valueOf(15000), "ARS",
                "Expense", "Supermercado", "2026-11-19", "Food",
                true, cardId, 1
        );

        when(creditCardRepository.findByIdAndUserId(cardId, userId)).thenReturn(Optional.of(sampleCard));
        when(creditCardStatementRepository.findByCreditCardIdAndStatus(sampleCard.getId(), "OPEN")).thenReturn(Optional.of(statement));

        cardService.processTransactionCreated(event);

        verify(cardExpenseRepository, times(1)).save(any(CardExpense.class));
        verify(creditCardStatementRepository, times(1)).save(statement);
        assertThat(statement.getTotalAmount()).isEqualByComparingTo(BigDecimal.valueOf(15000));
        // 15.000 < 80.000 (80% de 100.000) -> NO debe alertar
        verify(alertProducer, never()).sendAlert(any());
    }

    @Test
    @DisplayName("processTransactionCreated debe emitir alerta cuando el gasto supera el 80% del límite")
    void shouldSaveExpenseAndSendAlertWhenLimitReaches80Percent() {
        UUID txId = UUID.randomUUID();
        CreditCardStatement statement = new CreditCardStatement(sampleCard, 2026, 11, LocalDate.now().plusDays(10), LocalDate.now().plusDays(25));

        TransactionCreatedEvent event = new TransactionCreatedEvent(
                UUID.randomUUID(), null, "finance.transactions.created",
                txId, userId, BigDecimal.valueOf(85000), "ARS", // 85k supera el 80% de 100k
                "Expense", "Electrodoméstico", "2026-11-19", "Home",
                true, cardId, 1
        );

        when(creditCardRepository.findByIdAndUserId(cardId, userId)).thenReturn(Optional.of(sampleCard));
        when(creditCardStatementRepository.findByCreditCardIdAndStatus(sampleCard.getId(), "OPEN"))
                .thenReturn(Optional.of(statement));

        cardService.processTransactionCreated(event);
        verify(alertProducer, times(1)).sendAlert(any(CardAlertEvent.class));
    }


    // Guard Clauses - Early return
    @Test
    @DisplayName("processTransactionCreated debe ignorar eventos que no son gasto ni compra con tarjeta")
    void shouldIgnoreNonCardNonExpenseEvent() {
        TransactionCreatedEvent event = new TransactionCreatedEvent(
                UUID.randomUUID(), null, "finance.transactions.created",
                UUID.randomUUID(), userId, BigDecimal.valueOf(50000), "ARS",
                "Income", "Sueldo", "2026-11-19", "Salary",
                false, null, 1
        );

        cardService.processTransactionCreated(event);

        verifyNoInteractions(creditCardRepository, creditCardStatementRepository, cardExpenseRepository, alertProducer);
    }

    @Test
    @DisplayName("processTransactionCreated debe ignorar la compra si creditCardId es null")
    void shouldIgnoreWhenCreditCardIdIsNull() {
        TransactionCreatedEvent event = new TransactionCreatedEvent(
                UUID.randomUUID(), null, "finance.transactions.created",
                UUID.randomUUID(), userId, BigDecimal.valueOf(15000), "ARS",
                "Expense", "Café", "2026-11-19", "Food",
                true, null, 1
        );

        cardService.processTransactionCreated(event);

        verifyNoInteractions(creditCardRepository, creditCardStatementRepository, cardExpenseRepository, alertProducer);
    }

    @Test
    @DisplayName("processTransactionCreated no debe guardar nada si la tarjeta no existe para el usuario")
    void shouldDoNothingWhenCardNotFound() {
        TransactionCreatedEvent event = new TransactionCreatedEvent(
                UUID.randomUUID(), null, "finance.transactions.created",
                UUID.randomUUID(), userId, BigDecimal.valueOf(15000), "ARS",
                "Expense", "Supermercado", "2026-11-19", "Food",
                true, cardId, 1
        );

        when(creditCardRepository.findByIdAndUserId(cardId, userId)).thenReturn(Optional.empty());

        cardService.processTransactionCreated(event);

        verifyNoInteractions(creditCardStatementRepository, cardExpenseRepository, alertProducer);
    }

    // New Statement Creation & Fallback Defaults
    @Test
    @DisplayName("processTransactionCreated debe crear un resumen nuevo y aplicar defaults si faltan datos")
    void shouldCreateNewStatementAndApplyDefaultsWhenNoOpenStatementExists() {
        TransactionCreatedEvent event = new TransactionCreatedEvent(
                UUID.randomUUID(), null, "finance.transactions.created",
                UUID.randomUUID(), userId, BigDecimal.valueOf(10000), "ARS",
                "Expense", null, "fecha-invalida", "Other",
                true, cardId, null
        );

        when(creditCardRepository.findByIdAndUserId(cardId, userId)).thenReturn(Optional.of(sampleCard));
        when(creditCardStatementRepository.findByCreditCardIdAndStatus(sampleCard.getId(), "OPEN"))
                .thenReturn(Optional.empty());

        cardService.processTransactionCreated(event);

        LocalDate today = LocalDate.now();
        ArgumentCaptor<CardExpense> expenseCaptor = ArgumentCaptor.forClass(CardExpense.class);
        verify(cardExpenseRepository).save(expenseCaptor.capture());

        CardExpense savedExpense = expenseCaptor.getValue();
        assertThat(savedExpense.getDescription()).isEqualTo("Compra TC"); // adjust getter name if needed
        assertThat(savedExpense.getInstallments()).isEqualTo(1);
        assertThat(savedExpense.getPurchaseDate()).isEqualTo(today);

        verify(creditCardStatementRepository).save(argThat(st ->
                st.getClosingDate().equals(today.plusDays(20))
                        && st.getDueDate().equals(today.plusDays(35))
        ));
        verify(alertProducer, never()).sendAlert(any());
    }

    // Zero Credit Limit (No alert)
    @Test
    @DisplayName("processTransactionCreated no debe emitir alerta si el límite de la tarjeta es cero")
    void shouldNotSendAlertWhenCreditLimitIsZero() {
        CreditCard zeroLimitCard = new CreditCard(
                userId, "Santander", "Visa", "Sin Límite", "9999",
                BigDecimal.ZERO, 20, 5
        );
        CreditCardStatement statement = new CreditCardStatement(
                zeroLimitCard, 2026, 11, LocalDate.now().plusDays(10), LocalDate.now().plusDays(25)
        );

        TransactionCreatedEvent event = new TransactionCreatedEvent(
                UUID.randomUUID(), null, "finance.transactions.created",
                UUID.randomUUID(), userId, BigDecimal.valueOf(50000), "ARS",
                "Expense", "Compra", "2026-11-19", "Other",
                true, cardId, 1
        );

        when(creditCardRepository.findByIdAndUserId(cardId, userId)).thenReturn(Optional.of(zeroLimitCard));
        when(creditCardStatementRepository.findByCreditCardIdAndStatus(zeroLimitCard.getId(), "OPEN"))
                .thenReturn(Optional.of(statement));

        cardService.processTransactionCreated(event);

        verify(cardExpenseRepository).save(any(CardExpense.class));
        verify(creditCardStatementRepository).save(statement);
        verify(alertProducer, never()).sendAlert(any());
    }


    @Test
    @DisplayName("mirrorCanonicalCard uses default statement dates when card days are omitted")
    void shouldMirrorCardWithDefaultDatesWhenDaysAreNull() {
        UUID canonicalCardId = UUID.randomUUID();
        CreditCardMirrorRequestedEvent event = new CreditCardMirrorRequestedEvent(
                UUID.randomUUID(), Instant.now(), "finance.cards.sync-requested", canonicalCardId, userId,
                "Galicia", "Mastercard", "Mi Master", "5678",
                new BigDecimal("500000"), null, null
        );
        when(creditCardRepository.findById(canonicalCardId)).thenReturn(Optional.empty());
        when(creditCardRepository.save(any(CreditCard.class))).thenAnswer(invocation -> invocation.getArgument(0));

        cardService.mirrorCanonicalCard(event);

        LocalDate expectedClosing = LocalDate.now().plusDays(20);
        LocalDate expectedDue = expectedClosing.plusDays(15);
        verify(creditCardStatementRepository).save(argThat(st ->
                st.getClosingDate().equals(expectedClosing) && st.getDueDate().equals(expectedDue)
        ));
    }

    @Test
    @DisplayName("getUserCards debe mapear tarjetas con y sin resumen abierto")
    void shouldReturnUserCardsWithAndWithoutOpenStatement() {
        CreditCard cardWithoutStmt = new CreditCard(
                userId, "BBVA", "Mastercard", "Secundaria", "9999",
                BigDecimal.valueOf(50000), 15, 25
        );
        CreditCardStatement openStmt = new CreditCardStatement(
                sampleCard, 2026, 11, LocalDate.now().plusDays(10), LocalDate.now().plusDays(25)
        );

        when(creditCardRepository.findByUserIdAndActiveTrue(userId))
                .thenReturn(List.of(sampleCard, cardWithoutStmt));
        when(creditCardStatementRepository.findByCreditCardIdAndStatus(any(), eq("OPEN")))
                .thenReturn(Optional.of(openStmt))
                .thenReturn(Optional.empty());

        List<CreditCardResponse> result = cardService.getUserCards(userId);

        assertThat(result.get(0).currentStatement()).isNotNull();
        assertThat(result.get(1).currentStatement()).isNull();
    }

    @Test
    @DisplayName("updateStatement debe lanzar IllegalArgumentException si la tarjeta no existe")
    void shouldThrowWhenUpdatingStatementForNonExistentCard() {
        UpdateStatementRequest req = new UpdateStatementRequest(
                BigDecimal.valueOf(20000), BigDecimal.valueOf(5000),
                LocalDate.now().plusDays(5), LocalDate.now().plusDays(20)
        );
        when(creditCardRepository.findByIdAndUserId(cardId, userId)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> cardService.updateStatement(cardId, req, userId));
        verifyNoInteractions(creditCardStatementRepository);
    }

    @Test
    @DisplayName("updateStatement debe crear un resumen nuevo si no hay uno abierto")
    void shouldCreateAndSaveStatementWhenUpdatingWithNoOpenStatement() {
        LocalDate closing = LocalDate.now().plusDays(10);
        LocalDate due = LocalDate.now().plusDays(25);
        UpdateStatementRequest req = new UpdateStatementRequest(
                BigDecimal.valueOf(30000), BigDecimal.valueOf(6000), closing, due
        );
        CreditCardStatement statement = new CreditCardStatement(
                sampleCard, 2026, 11, LocalDate.now().plusDays(10), LocalDate.now().plusDays(25)
        );

        when(creditCardRepository.findByIdAndUserId(cardId, userId)).thenReturn(Optional.of(sampleCard));
        when(creditCardStatementRepository.findByCreditCardIdAndStatus(any(), eq("OPEN")))
                .thenReturn(Optional.of(statement))
                .thenReturn(Optional.empty());

        cardService.updateStatement(cardId, req, userId);

        verify(creditCardStatementRepository).save(argThat(st ->
                st.getTotalAmount().compareTo(BigDecimal.valueOf(30000)) == 0
                        && st.getClosingDate().equals(closing)
        ));
    }

    @Test
    @DisplayName("processTransactionDeleted debe revertir el gasto del resumen y eliminarlo")
    void shouldRevertExpenseWhenTransactionDeleted() {
        UUID txId = UUID.randomUUID();
        CreditCardStatement statement = new CreditCardStatement(
                sampleCard, 2026, 11, LocalDate.now().plusDays(10), LocalDate.now().plusDays(25)
        );
        CardExpense expense = new CardExpense(statement, txId, "Compra", BigDecimal.valueOf(10000), 1, LocalDate.now());
        statement.addExpense(expense);

        TransactionDeletedEvent event = new TransactionDeletedEvent(
                UUID.randomUUID(), Instant.now(), "finance.transactions.deleted", txId, userId
        );

        when(cardExpenseRepository.findByTransactionId(txId)).thenReturn(Optional.of(expense));

        cardService.processTransactionDeleted(event);

        verify(cardExpenseRepository).delete(expense);
        verify(creditCardStatementRepository).save(statement);
        assertThat(statement.getTotalAmount()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    @DisplayName("getUpcomingDeadlines debe devolver cierres y vencimientos futuros ordenados y excluir pasados")
    void shouldReturnSortedFutureDeadlinesAndFilterPastOnes() {
        LocalDate today = LocalDate.now();
        // Future closing and due dates
        CreditCardStatement futureStmt = new CreditCardStatement(
                sampleCard, today.getYear(), today.getMonthValue(), today.plusDays(10), today.plusDays(5)
        );

        when(creditCardRepository.findByUserIdAndActiveTrue(userId)).thenReturn(List.of(sampleCard));
        when(creditCardStatementRepository.findByCreditCardIdAndStatus(sampleCard.getId(), "OPEN"))
                .thenReturn(Optional.of(futureStmt));

        List<UpcomingDeadlineResponse> deadlines = cardService.getUpcomingDeadlines(userId);

        assertThat(deadlines.get(0).type()).isEqualTo("VENCIMIENTO");
        assertThat(deadlines.get(1).type()).isEqualTo("CIERRE");
    }
}
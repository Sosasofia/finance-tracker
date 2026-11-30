package com.financetracker.cardservice.repository;

import com.financetracker.cardservice.domain.CreditCard;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class CreditCardRepositoryTest {
     @Autowired
    TestEntityManager entityManager;

     @Autowired
     private CreditCardRepository creditCardRepository;

    @Test
    @DisplayName("findByUserIdAndActiveTrue debe devolver solo tarjetas activas del usuario")
    void shouldFindOnlyActiveCardsForUser() {
        UUID userId = UUID.randomUUID();
        UUID otherUserId = UUID.randomUUID();

        CreditCard activeCard = new CreditCard(userId, "Santander", "Visa", "Activa", "1234", BigDecimal.valueOf(100000), 20, 5);
        CreditCard inactiveCard = new CreditCard(userId, "Galicia", "Visa", "Inactiva", "5678", BigDecimal.valueOf(50000), 15, 25);
        inactiveCard.deactivate();
        CreditCard otherUserCard = new CreditCard(otherUserId, "BBVA", "Mastercard", "Otra", "9999", BigDecimal.valueOf(80000), 10, 20);

        creditCardRepository.saveAllAndFlush(List.of(activeCard, inactiveCard, otherUserCard));

        List<CreditCard> result = creditCardRepository.findByUserIdAndActiveTrue(userId);

        assertThat(result)
                .hasSize(1)
                .extracting(CreditCard::getLastFourDigits)
                .containsExactly("1234");
    }

    @Test
    @DisplayName("findByIdAndUserId debe devolver la tarjeta solo si pertenece al usuario")
    void shouldFindCardByIdAndUserIdOnlyForOwner() {
        UUID ownerId = UUID.randomUUID();
        UUID intruderId = UUID.randomUUID();

        CreditCard saved = creditCardRepository.saveAndFlush(
                new CreditCard(ownerId, "Santander", "Visa", "Mi Visa", "1234", BigDecimal.valueOf(100000), 20, 5)
        );

        assertThat(creditCardRepository.findByIdAndUserId(saved.getId(), ownerId)).isPresent();
        assertThat(creditCardRepository.findByIdAndUserId(saved.getId(), intruderId)).isEmpty();
    }

    @Test
    @DisplayName("findFirstByUserIdAndActiveTrue debe devolver vacío si no hay tarjetas activas")
    void shouldReturnEmptyWhenNoActiveCardExists() {
        UUID userId = UUID.randomUUID();
        CreditCard inactiveCard = new CreditCard(userId, "Galicia", "Visa", "Inactiva", "5678", BigDecimal.valueOf(50000), 15, 25);
        inactiveCard.deactivate();
        creditCardRepository.saveAndFlush(inactiveCard);

        Optional<CreditCard> result = creditCardRepository.findFirstByUserIdAndActiveTrue(userId);

        assertThat(result).isEmpty();
    }
}
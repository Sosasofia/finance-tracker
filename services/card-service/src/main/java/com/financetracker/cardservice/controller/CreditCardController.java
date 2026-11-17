package com.financetracker.cardservice.controller;

import com.financetracker.cardservice.domain.CreditCard;
import com.financetracker.cardservice.dto.CreateCardRequest;
import com.financetracker.cardservice.dto.CreditCardResponse;
import com.financetracker.cardservice.dto.UpcomingDeadlineResponse;
import com.financetracker.cardservice.dto.UpdateStatementRequest;
import com.financetracker.cardservice.service.CardService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/credit-cards")
@CrossOrigin(origins = "*")
public class CreditCardController {

    private final CardService cardService;

    public CreditCardController(CardService cardService) {
        this.cardService = cardService;
    }

    @PostMapping
    public ResponseEntity<CreditCard> createCard(
            @RequestHeader(value = "X-User-Id", defaultValue = "00000000-0000-0000-0000-000000000001") UUID userId,
            @Valid @RequestBody CreateCardRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(cardService.createCard(request, userId));
    }

    @GetMapping
    public ResponseEntity<List<CreditCardResponse>> getCards(
            @RequestHeader(value = "X-User-Id", defaultValue = "00000000-0000-0000-0000-000000000001") UUID userId) {
        return ResponseEntity.ok(cardService.getUserCards(userId));
    }

    @PutMapping("/{cardId}/statement")
    public ResponseEntity<Void> updateStatement(
            @PathVariable UUID cardId,
            @RequestHeader(value = "X-User-Id", defaultValue = "00000000-0000-0000-0000-000000000001") UUID userId,
            @RequestBody UpdateStatementRequest request) {
        cardService.updateStatement(cardId, request, userId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/upcoming")
    public ResponseEntity<List<UpcomingDeadlineResponse>> getUpcomingDeadlines(
            @RequestHeader(value = "X-User-Id", defaultValue = "00000000-0000-0000-0000-000000000001") UUID userId) {
        return ResponseEntity.ok(cardService.getUpcomingDeadlines(userId));
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of(
                "status", "UP",
                "service", "card-service",
                "language", "Java 21 + Spring Boot 3"
        ));
    }
}
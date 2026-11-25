package com.financetracker.cardservice.controller;

import tools.jackson.databind.ObjectMapper;
import com.financetracker.cardservice.domain.CreditCard;
import com.financetracker.cardservice.dto.CreateCardRequest;
import com.financetracker.cardservice.dto.CreditCardResponse;
import com.financetracker.cardservice.dto.UpcomingDeadlineResponse;
import com.financetracker.cardservice.service.CardService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(CreditCardController.class)
@ActiveProfiles("test")
class CreditCardControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private CardService cardService;

    @Test
    @DisplayName("POST /api/credit-cards con payload válido devuelve 201 Created")
    void shouldReturn201WhenCreateCardIsValid() throws Exception {
        UUID userId = UUID.randomUUID();
        CreateCardRequest request = new CreateCardRequest(
                "Galicia", "Visa", "Mi Galicia", "9876",
                BigDecimal.valueOf(250000), 20, 5
        );
        CreditCard card = new CreditCard(userId, "Galicia", "Visa", "Mi Galicia", "9876", BigDecimal.valueOf(250000), 20, 5);

        when(cardService.createCard(any(CreateCardRequest.class), eq(userId))).thenReturn(card);

        mockMvc.perform(post("/api/credit-cards")
                        .header("X-User-Id", userId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bankName").value("Galicia"))
                .andExpect(jsonPath("$.lastFourDigits").value("9876"));
    }

    @Test
    @DisplayName("POST /api/credit-cards con dígitos inválidos devuelve 400 Bad Request")
    void shouldReturn400WhenLastFourDigitsIsInvalid() throws Exception {
        CreateCardRequest invalidRequest = new CreateCardRequest(
                "Galicia", "Visa", "Mi Galicia", "12",
                BigDecimal.valueOf(250000), 20, 5
        );

        mockMvc.perform(post("/api/credit-cards")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /api/credit-cards devuelve 200 OK y lista de tarjetas")
    void shouldReturn200AndCardList() throws Exception {
        UUID userId = UUID.randomUUID();
        CreditCardResponse responseDto = new CreditCardResponse(
                UUID.randomUUID(), "Santander", "Mastercard", "Principal",
                "4321", BigDecimal.valueOf(300000), true, null
        );

        when(cardService.getUserCards(userId)).thenReturn(List.of(responseDto));

        mockMvc.perform(get("/api/credit-cards")
                        .header("X-User-Id", userId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].bankName").value("Santander"))
                .andExpect(jsonPath("$[0].lastFourDigits").value("4321"));
    }

    @Test
    @DisplayName("GET /api/credit-cards/upcoming devuelve 200 OK con próximos vencimientos")
    void shouldReturnUpcomingDeadlines() throws Exception {
        UUID userId = UUID.randomUUID();
        UpcomingDeadlineResponse deadline = new UpcomingDeadlineResponse(
                UUID.randomUUID(), "Santander", "4321", "VENCIMIENTO",
                LocalDate.now().plusDays(5), BigDecimal.valueOf(45000)
        );

        when(cardService.getUpcomingDeadlines(userId)).thenReturn(List.of(deadline));

        mockMvc.perform(get("/api/credit-cards/upcoming")
                        .header("X-User-Id", userId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].type").value("VENCIMIENTO"))
                .andExpect(jsonPath("$[0].totalAmount").value(45000));
    }

    @Test
    @DisplayName("GET /api/credit-cards/health devuelve 200 UP")
    void shouldReturnHealthStatus() throws Exception {
        mockMvc.perform(get("/api/credit-cards/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.service").value("card-service"));
    }
}
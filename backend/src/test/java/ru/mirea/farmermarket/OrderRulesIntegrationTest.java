package ru.mirea.farmermarket;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import ru.mirea.farmermarket.domain.Role;
import ru.mirea.farmermarket.domain.UserAccount;
import ru.mirea.farmermarket.repository.UserAccountRepository;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/** Проверяет бизнес-правила заказов и справочника покупателей через REST API. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OrderRulesIntegrationTest {

    private static final String PASSWORD = "Valid-Temp-2026!";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired UserAccountRepository users;
    @Autowired PasswordEncoder encoder;

    @Test
    void businessRulesAndComputedPriorityAreEnforcedOnServer() throws Exception {
        createUser("rules-admin@example.com", Role.ADMIN);
        createUser("rules-manager@example.com", Role.MANAGER);
        String admin = login("rules-admin@example.com");
        String manager = login("rules-manager@example.com");

        JsonNode customer = send(json(post("/api/customers"), admin,
                Map.of("name", "Тестовый покупатель", "phone", "+7-900-000-00-01", "email", "rules-customer@example.com")), 201);
        String customerId = customer.get("id").asText();

        JsonNode order = send(json(post("/api/orders"), manager,
                orderBody("RULE-1001", customerId, "CREATED", "1250.00", false, null)), 201);
        assertThat(order.get("priority").asText()).isEqualTo("HIGH");
        String orderId = order.get("id").asText();

        JsonNode notPaidCompleted = send(json(post("/api/orders"), manager,
                orderBody("RULE-1002", customerId, "COMPLETED", "500.00", false, null)), 400);
        assertThat(notPaidCompleted.get("message").asText()).contains("Правило №4");

        JsonNode zeroTotal = send(json(post("/api/orders"), manager,
                orderBody("RULE-1003", customerId, "CREATED", "0.00", false, null)), 400);
        assertThat(zeroTotal.get("validationErrors").has("totalPrice")).isTrue();

        JsonNode duplicate = send(json(post("/api/orders"), manager,
                orderBody("RULE-1001", customerId, "CREATED", "300.00", false, null)), 409);
        assertThat(duplicate.get("code").asText()).isEqualTo("CONFLICT");

        String secondCustomerId = send(json(post("/api/customers"), admin,
                Map.of("name", "Отключаемый покупатель", "phone", "+7-900-000-00-02", "email", "rules-customer-2@example.com")), 201)
                .get("id").asText();
        send(patch("/api/customers/" + secondCustomerId + "/active?active=false&version=0")
                        .header("Authorization", "Bearer " + admin), 200);
        JsonNode inactive = send(json(post("/api/orders"), manager,
                orderBody("RULE-1004", secondCustomerId, "CREATED", "700.00", false, null)), 400);
        assertThat(inactive.get("message").asText()).contains("Правило №1");

        long version = currentVersion(orderId, manager);
        JsonNode paidAndCompleted = send(json(put("/api/orders/" + orderId), manager,
                orderBody("RULE-1001", customerId, "COMPLETED", "1250.00", true, version)), 200);
        assertThat(paidAndCompleted.get("priority").asText()).isEqualTo("NOT_APPLICABLE");

        version = currentVersion(orderId, manager);
        JsonNode editFinal = send(json(put("/api/orders/" + orderId), manager,
                orderBody("RULE-1001", customerId, "PROCESSING", "1250.00", true, version)), 400);
        assertThat(editFinal.get("message").asText()).contains("Правило №3");

        JsonNode archiveCompleted = send(delete("/api/orders/" + orderId)
                .header("Authorization", "Bearer " + manager), 400);
        assertThat(archiveCompleted.get("message").asText()).contains("Правило №5");
    }

    @Test
    void archiveRestoreAndSmartSearchUseOrderState() throws Exception {
        createUser("search-manager@example.com", Role.MANAGER);
        createUser("search-admin@example.com", Role.ADMIN);
        String manager = login("search-manager@example.com");
        String admin = login("search-admin@example.com");

        String customerId = send(json(post("/api/customers"), admin,
                Map.of("name", "Поисковый покупатель", "phone", "+7-900-000-00-03", "email", "search-customer@example.com")), 201)
                .get("id").asText();
        String orderId = send(json(post("/api/orders"), manager,
                orderBody("SEARCH-2001", customerId, "CONFIRMED", "2500.00", false, null)), 201).get("id").asText();

        JsonNode byStatus = send(get("/api/orders").param("q", "SEARCH-2001 статус:подтвержден").param("size", "100")
                .header("Authorization", "Bearer " + manager), 200);
        assertThat(byStatus.get("totalElements").asLong()).isEqualTo(1);

        JsonNode byAmount = send(get("/api/orders").param("q", "SEARCH-2001 сумма>=5000").param("size", "100")
                .header("Authorization", "Bearer " + manager), 200);
        assertThat(byAmount.get("totalElements").asLong()).isZero();

        send(delete("/api/orders/" + orderId).header("Authorization", "Bearer " + manager), 200);

        JsonNode activeOnly = send(get("/api/orders").param("q", "SEARCH-2001").param("size", "100")
                .header("Authorization", "Bearer " + manager), 200);
        assertThat(activeOnly.get("totalElements").asLong()).isZero();

        JsonNode archivedToo = send(get("/api/orders").param("q", "SEARCH-2001 архив:все").param("size", "100")
                .header("Authorization", "Bearer " + manager), 200);
        assertThat(archivedToo.get("totalElements").asLong()).isEqualTo(1);
        assertThat(archivedToo.get("content").get(0).get("archived").asBoolean()).isTrue();

        send(post("/api/orders/" + orderId + "/restore").header("Authorization", "Bearer " + manager), 200);

        JsonNode analytics = send(get("/api/analytics/summary").header("Authorization", "Bearer " + manager), 200);
        assertThat(analytics.get("total").asLong()).isPositive();
    }

    private long currentVersion(String orderId, String token) throws Exception {
        return send(get("/api/orders/" + orderId).header("Authorization", "Bearer " + token), 200).get("version").asLong();
    }

    private Map<String, Object> orderBody(String number, String customerId, String status,
                                          String total, boolean paid, Long version) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("orderNumber", number);
        body.put("customerId", customerId);
        body.put("status", status);
        body.put("totalPrice", new BigDecimal(total));
        body.put("deliveryType", "PICKUP");
        body.put("paid", paid);
        body.put("tags", List.of("тест"));
        body.put("version", version);
        return body;
    }

    private MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder builder, String token, Object body) throws Exception {
        return builder.header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(body));
    }

    private JsonNode send(MockHttpServletRequestBuilder builder, int expectedStatus) throws Exception {
        MvcResult result = mvc.perform(builder).andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                .status().is(expectedStatus)).andReturn();
        String body = result.getResponse().getContentAsString();
        return body.isBlank() ? mapper.createObjectNode() : mapper.readTree(body);
    }

    private void createUser(String email, Role role) {
        UserAccount user = new UserAccount(UUID.randomUUID(), email, email, encoder.encode(PASSWORD), Set.of(role));
        user.setPasswordChangeRequired(false);
        users.save(user);
    }

    private String login(String email) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("email", email, "password", PASSWORD))))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andReturn();
        return mapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
    }
}

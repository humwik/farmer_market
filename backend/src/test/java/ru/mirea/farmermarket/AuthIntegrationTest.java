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
import ru.mirea.farmermarket.domain.Role;
import ru.mirea.farmermarket.domain.UserAccount;
import ru.mirea.farmermarket.repository.UserAccountRepository;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthIntegrationTest {

    private static final String PASSWORD = "Valid-Temp-2026!";
    private static final String NEW_PASSWORD = "New-Strong-2026!";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired UserAccountRepository users;
    @Autowired PasswordEncoder encoder;

    @Test
    void rolesAreEnforcedAndCreatedUserNeverExposesPassword() throws Exception {
        createUser("viewer@example.com", false, Role.VIEWER);
        createUser("admin@example.com", false, Role.ADMIN);

        String viewerToken = login("viewer@example.com", PASSWORD).accessToken();
        mvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + viewerToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        String adminToken = login("admin@example.com", PASSWORD).accessToken();
        MvcResult created = mvc.perform(post("/api/admin/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "email", "manager@example.com",
                                "displayName", "Manager",
                                "temporaryPassword", "Temporary-Farmer-2026!",
                                "roles", new String[]{"MANAGER"}))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.passwordChangeRequired").value(true))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.temporaryPassword").doesNotExist())
                .andReturn();

        JsonNode body = mapper.readTree(created.getResponse().getContentAsString());
        assertThat(body.has("password")).isFalse();
        UserAccount stored = users.findByEmailIgnoreCase("manager@example.com").orElseThrow();
        assertThat(stored.getPasswordHash()).isNotEqualTo("Temporary-Farmer-2026!");
        assertThat(encoder.matches("Temporary-Farmer-2026!", stored.getPasswordHash())).isTrue();
    }

    @Test
    void temporaryPasswordMustBeChangedBeforeUsingApi() throws Exception {
        createUser("first-admin@example.com", true, Role.ADMIN);
        Tokens tokens = login("first-admin@example.com", PASSWORD);

        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + tokens.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.passwordChangeRequired").value(true));

        mvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + tokens.accessToken()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"));

        mvc.perform(post("/api/auth/change-initial-password")
                        .header("Authorization", "Bearer " + tokens.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("newPassword", NEW_PASSWORD))))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + tokens.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.passwordChangeRequired").value(false));

        mvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + tokens.accessToken()))
                .andExpect(status().isOk());
    }

    @Test
    void refreshTokenRotatesAndLogoutRevokesSession() throws Exception {
        createUser("refresh@example.com", false, Role.VIEWER);
        Tokens first = login("refresh@example.com", PASSWORD);
        Tokens second = refresh(first.refreshToken());

        assertThat(second.refreshToken()).isNotEqualTo(first.refreshToken());
        mvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("refreshToken", first.refreshToken()))))
                .andExpect(status().isUnauthorized());

        mvc.perform(post("/api/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("refreshToken", second.refreshToken()))))
                .andExpect(status().isNoContent());

        mvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("refreshToken", second.refreshToken()))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void webClientReceivesRefreshTokenOnlyInHttpOnlyCookie() throws Exception {
        createUser("web@example.com", false, Role.VIEWER);
        MvcResult result = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "email", "web@example.com",
                                "password", PASSWORD,
                                "clientType", "WEB"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andExpect(header().exists("Set-Cookie"))
                .andReturn();

        JsonNode body = mapper.readTree(result.getResponse().getContentAsString());
        assertThat(body.has("refreshToken")).isFalse();
        String cookie = result.getResponse().getHeader("Set-Cookie");
        assertThat(cookie).contains("farmer_market_refresh=").contains("HttpOnly").contains("SameSite=Strict");
    }

    @Test
    void repeatedFailuresTemporarilyLockAccount() throws Exception {
        createUser("locked@example.com", false, Role.VIEWER);

        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(mapper.writeValueAsString(Map.of(
                                    "email", "locked@example.com", "password", "Wrong-Password-2026!"))))
                    .andExpect(status().isUnauthorized());
        }

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "email", "locked@example.com", "password", PASSWORD))))
                .andExpect(status().isUnauthorized());

        assertThat(users.findByEmailIgnoreCase("locked@example.com").orElseThrow().getLockedUntil()).isNotNull();
    }

    @Test
    void passwordChangeRevokesOldRefreshSessions() throws Exception {
        createUser("password@example.com", false, Role.VIEWER);
        Tokens tokens = login("password@example.com", PASSWORD);

        mvc.perform(post("/api/auth/change-password")
                        .header("Authorization", "Bearer " + tokens.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "currentPassword", PASSWORD,
                                "newPassword", NEW_PASSWORD))))
                .andExpect(status().isNoContent());

        mvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("refreshToken", tokens.refreshToken()))))
                .andExpect(status().isUnauthorized());

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "email", "password@example.com", "password", PASSWORD))))
                .andExpect(status().isUnauthorized());

        login("password@example.com", NEW_PASSWORD);
    }

    private UserAccount createUser(String email, boolean passwordChangeRequired, Role... roles) {
        UserAccount user = new UserAccount(UUID.randomUUID(), email, email, encoder.encode(PASSWORD), Set.of(roles));
        user.setPasswordChangeRequired(passwordChangeRequired);
        return users.save(user);
    }

    private Tokens login(String email, String password) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        return tokens(mapper.readTree(result.getResponse().getContentAsString()));
    }

    private Tokens refresh(String refreshToken) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("refreshToken", refreshToken))))
                .andExpect(status().isOk())
                .andReturn();
        return tokens(mapper.readTree(result.getResponse().getContentAsString()));
    }

    private static Tokens tokens(JsonNode body) {
        return new Tokens(body.get("accessToken").asText(), body.get("refreshToken").asText());
    }

    private record Tokens(String accessToken, String refreshToken) {
    }
}

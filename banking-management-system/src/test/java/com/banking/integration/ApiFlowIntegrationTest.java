package com.banking.integration;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** HTTP-level check of security wiring, validation, JSON shapes and the happy path. */
@AutoConfigureMockMvc
class ApiFlowIntegrationTest extends AbstractMySqlIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void unauthenticatedRequestsAreRejectedWith401() throws Exception {
        mockMvc.perform(get("/api/accounts/1"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void invalidRegistrationReturns400WithFieldErrors() throws Exception {
        mockMvc.perform(post("/api/customers/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"\",\"email\":\"not-an-email\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.fieldErrors").exists());
    }

    @Test
    void wrongPasswordReturns401() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"nobody@test.com\",\"password\":\"Wrong@123\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void customerJourneyRegisterLoginOpenAccountDepositCheckBalance() throws Exception {
        String email = "api-" + UUID.randomUUID() + "@test.com";
        String mobile = "9" + String.format("%09d", ThreadLocalRandom.current().nextLong(1_000_000_000L));

        mockMvc.perform(post("/api/customers/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Api\",\"lastName\":\"Tester\",\"email\":\"" + email
                                + "\",\"mobile\":\"" + mobile + "\",\"dateOfBirth\":\"1995-01-01\","
                                + "\"address\":\"Chennai\",\"password\":\"Password@123\"}"))
                .andExpect(status().isCreated());

        String loginBody = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"Password@123\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(loginBody, "$.data.accessToken");

        String accountBody = mockMvc.perform(post("/api/accounts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountType\":\"SAVINGS\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Integer accountId = JsonPath.read(accountBody, "$.data.id");

        mockMvc.perform(post("/api/transactions/deposit")
                        .header("Authorization", "Bearer " + token)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountId\":" + accountId + ",\"amount\":2500.75,\"description\":\"salary\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));

        mockMvc.perform(get("/api/accounts/" + accountId + "/balance")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.balance").value(2500.75));

        mockMvc.perform(post("/api/transactions/deposit")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountId\":" + accountId + ",\"amount\":10.00}"))
                .andExpect(status().isBadRequest()); // Idempotency-Key header is mandatory
    }

    @Test
    void customerTokenIsForbiddenFromStaffAndAdminEndpoints() throws Exception {
        String email = "role-" + UUID.randomUUID() + "@test.com";
        String mobile = "9" + String.format("%09d", ThreadLocalRandom.current().nextLong(1_000_000_000L));
        mockMvc.perform(post("/api/customers/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Role\",\"lastName\":\"Check\",\"email\":\"" + email
                                + "\",\"mobile\":\"" + mobile + "\",\"dateOfBirth\":\"1995-01-01\","
                                + "\"address\":\"Chennai\",\"password\":\"Password@123\"}"))
                .andExpect(status().isCreated());
        String loginBody = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"Password@123\"}"))
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(loginBody, "$.data.accessToken");

        mockMvc.perform(get("/api/staff/dashboard").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/audit/ledger").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/users").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }
}

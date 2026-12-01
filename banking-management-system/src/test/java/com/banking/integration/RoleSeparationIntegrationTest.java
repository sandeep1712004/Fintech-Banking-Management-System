package com.banking.integration;

import com.banking.admin.dto.CreateStaffUserRequest;
import com.banking.admin.service.AdminService;
import com.banking.common.enums.RoleName;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Separate logins and the admin / bank-manager permission split, over real HTTP and real MySQL. */
@AutoConfigureMockMvc
class RoleSeparationIntegrationTest extends AbstractMySqlIntegrationTest {

    private static final String PASSWORD = "Password@123";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AdminService adminService;

    private String createStaff(RoleName role) {
        String email = role.name().toLowerCase() + "-" + UUID.randomUUID() + "@test.com";
        adminService.createStaffUser(new CreateStaffUserRequest(email, PASSWORD, role));
        return email;
    }

    private int loginStatus(String path, String email) throws Exception {
        return mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andReturn().getResponse().getStatus();
    }

    private String token(String path, String email) throws Exception {
        String body = mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.data.accessToken");
    }

    @Test
    void eachRoleCanOnlyUseItsOwnLoginEndpoint() throws Exception {
        String admin = createStaff(RoleName.ADMIN);
        String manager = createStaff(RoleName.BANK_MANAGER);

        assertThat(loginStatus("/api/auth/admin/login", admin)).isEqualTo(200);
        assertThat(loginStatus("/api/auth/manager/login", admin)).isEqualTo(403);
        assertThat(loginStatus("/api/auth/login", admin)).isEqualTo(403);

        assertThat(loginStatus("/api/auth/manager/login", manager)).isEqualTo(200);
        assertThat(loginStatus("/api/auth/admin/login", manager)).isEqualTo(403);
        assertThat(loginStatus("/api/auth/login", manager)).isEqualTo(403);
    }

    @Test
    void bankManagerCanViewButCannotChangeOrAdminister() throws Exception {
        String bearer = "Bearer " + token("/api/auth/manager/login", createStaff(RoleName.BANK_MANAGER));

        mockMvc.perform(get("/api/staff/dashboard").header("Authorization", bearer)).andExpect(status().isOk());
        mockMvc.perform(get("/api/accounts/999999").header("Authorization", bearer)).andExpect(status().isNotFound());

        mockMvc.perform(patch("/api/accounts/999999/deactivate").header("Authorization", bearer))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/accounts/999999/activate").header("Authorization", bearer))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/customers/1/status").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"SUSPENDED\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/users").header("Authorization", bearer)).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/users").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"x@test.com\",\"password\":\"" + PASSWORD + "\",\"role\":\"ADMIN\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/transactions/deposit").header("Authorization", bearer)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountId\":1,\"amount\":10.00}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminPassesTheAdminOnlyChecks() throws Exception {
        String bearer = "Bearer " + token("/api/auth/admin/login", createStaff(RoleName.ADMIN));

        // authorised, so the request reaches the service, which reports the unknown account (404, not 403)
        mockMvc.perform(patch("/api/accounts/999999/deactivate").header("Authorization", bearer))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/users").header("Authorization", bearer)).andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/audit/ledger").header("Authorization", bearer)).andExpect(status().isOk());
    }
}

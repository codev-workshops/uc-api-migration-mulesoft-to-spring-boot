package com.workshop.employee;

import java.sql.SQLException;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.CannotGetJdbcConnectionException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EmployeeEndpointsTests {

    private static final String GOALS_PATH = "/api/employee/{employeeId}/goals";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @MockitoSpyBean
    private JdbcTemplate jdbc;

    @Test
    void healthReturnsDatabaseStatus() throws Exception {
        mvc.perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.database").value("connected"));
    }

    @Test
    void healthReturns503WhenProbeFails() throws Exception {
        doThrow(new CannotGetJdbcConnectionException("offline")).when(jdbc).queryForObject("SELECT 1", Integer.class);

        mvc.perform(get("/health"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value("Database unavailable"))
                .andExpect(jsonPath("$.errorCode").value("DATABASE_UNAVAILABLE"))
                .andExpect(jsonPath("$.timestamp").isString());
    }

    @Test
    void validCredentialsReturnBearerTokenWithOneHourLifetime() throws Exception {
        requestToken("client_credentials", "demo-secret")
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.access_token").isNotEmpty())
                .andExpect(jsonPath("$.token_type").value("Bearer"))
                .andExpect(jsonPath("$.expires_in").value(3600));
    }

    @Test
    void invalidCredentialsReturn401() throws Exception {
        requestToken("client_credentials", "wrong-secret")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").isString())
                .andExpect(jsonPath("$.errorCode").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.timestamp").isString());
    }

    @Test
    void unsupportedGrantReturns401() throws Exception {
        requestToken("password", "demo-secret")
                .andExpect(status().isUnauthorized());
    }

    @Test
    void missingTokenReturns401BeforeAnyDatabaseQuery() throws Exception {
        mvc.perform(get(GOALS_PATH, "EMP001"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.message").isString())
                .andExpect(jsonPath("$.errorCode").value("INVALID_TOKEN"))
                .andExpect(jsonPath("$.timestamp").isString());
        verifyNoInteractions(jdbc);
    }

    @Test
    void malformedTokenReturns401BeforeAnyDatabaseQuery() throws Exception {
        goals("EMP001", "Bearer token with spaces")
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(jdbc);
    }

    @Test
    void unknownTokenReturns401() throws Exception {
        goals("EMP001", "Bearer unknown-token")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid or expired access token"));
    }

    @Test
    void expiredTokenReturns401() throws Exception {
        String token = issueToken();
        jdbc.update("UPDATE api_clients SET expires_at = CURRENT_TIMESTAMP - INTERVAL '1' SECOND WHERE access_token = ?",
                token);

        goals("EMP001", "Bearer " + token)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid or expired access token"));
    }

    @Test
    void validTokenReturnsFlatGoalsArray() throws Exception {
        goals("EMP001", "Bearer " + issueToken())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0]").isString())
                .andExpect(jsonPath("$[1]").isString());
    }

    @Test
    void missingEmployeeGoalsReturn404() throws Exception {
        goals("UNKNOWN", "Bearer " + issueToken())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("No goals found for employee UNKNOWN"))
                .andExpect(jsonPath("$.errorCode").value("GOALS_NOT_FOUND"))
                .andExpect(jsonPath("$.timestamp").isString());
    }

    @Test
    void goalsConnectionFailureReturns503() throws Exception {
        String token = issueToken();
        doThrow(new DataRetrievalFailureException("connection lost", new SQLException("connection lost", "08006")))
                .when(jdbc).queryForList(anyString(), eq(String.class), eq("EMP001"));

        goals("EMP001", "Bearer " + token)
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.errorCode").value("DATABASE_UNAVAILABLE"));
    }

    @Test
    void goalsQueryFailureReturns500() throws Exception {
        String token = issueToken();
        doThrow(new DataRetrievalFailureException("query failed"))
                .when(jdbc).queryForList(anyString(), eq(String.class), eq("EMP001"));

        goals("EMP001", "Bearer " + token)
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("Database query failed"))
                .andExpect(jsonPath("$.errorCode").value("DATABASE_ERROR"));
    }

    private ResultActions goals(String employeeId, String authorization) throws Exception {
        return mvc.perform(get(GOALS_PATH, employeeId).header(HttpHeaders.AUTHORIZATION, authorization));
    }

    private ResultActions requestToken(String grantType, String secret) throws Exception {
        return mvc.perform(post("/oauth/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .content("grant_type=" + grantType + "&client_id=demo-client&client_secret=" + secret));
    }

    private String issueToken() throws Exception {
        String response = requestToken("client_credentials", "demo-secret")
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(response).get("access_token").asText();
    }
}

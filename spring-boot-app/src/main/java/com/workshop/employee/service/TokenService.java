package com.workshop.employee.service;

import java.util.UUID;

import com.workshop.employee.dto.TokenResponse;
import com.workshop.employee.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class TokenService {

    private static final int TOKEN_LIFETIME_SECONDS = 3600;

    private final JdbcTemplate jdbc;

    public TokenService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public TokenResponse issueToken(String grantType, String clientId, String clientSecret) {
        if (!"client_credentials".equals(grantType) || clientId == null || clientId.isBlank()
                || clientSecret == null || clientSecret.isBlank()) {
            throw invalidCredentials();
        }

        String token = UUID.randomUUID().toString();
        int updated = jdbc.update("""
                UPDATE api_clients
                SET access_token = ?, expires_at = CURRENT_TIMESTAMP + INTERVAL '1' HOUR
                WHERE client_id = ? AND client_secret = ?
                """, token, clientId, clientSecret);
        if (updated == 0) {
            throw invalidCredentials();
        }
        return new TokenResponse(token, "Bearer", TOKEN_LIFETIME_SECONDS);
    }

    public void validateToken(String token) {
        boolean valid = Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (
                    SELECT 1 FROM api_clients
                    WHERE access_token = ? AND expires_at > CURRENT_TIMESTAMP
                )
                """, Boolean.class, token));
        if (!valid) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_TOKEN", "Invalid or expired access token");
        }
    }

    private ApiException invalidCredentials() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid client credentials or grant type");
    }
}

package com.workshop.employee.exception;

import java.sql.SQLException;
import java.time.Instant;

import com.workshop.employee.dto.ErrorResponse;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.CannotGetJdbcConnectionException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ErrorResponse> handleApiException(ApiException exception) {
        return error(exception.status(), exception.errorCode(), exception.getMessage());
    }

    @ExceptionHandler(DataAccessException.class)
    ResponseEntity<ErrorResponse> handleDataAccessException(DataAccessException exception) {
        if (exception instanceof CannotGetJdbcConnectionException
                || exception.getMostSpecificCause() instanceof SQLException sqlException
                && sqlException.getSQLState() != null && sqlException.getSQLState().startsWith("08")) {
            return error(HttpStatus.SERVICE_UNAVAILABLE, "DATABASE_UNAVAILABLE", "Database unavailable");
        }
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "DATABASE_ERROR", "Database query failed");
    }

    private ResponseEntity<ErrorResponse> error(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).body(new ErrorResponse(message, code, Instant.now()));
    }
}

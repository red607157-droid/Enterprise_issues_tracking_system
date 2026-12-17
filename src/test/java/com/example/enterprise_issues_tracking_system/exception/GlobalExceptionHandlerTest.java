package com.example.enterprise_issues_tracking_system.exception;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.multipart.MultipartException;

import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();
    private final MockHttpServletRequest request = new MockHttpServletRequest("POST", "/x");

    @Test
    void handleMultipart_shouldReturnAFixedMessage() {
        var response = handler.handleMultipart(new MultipartException("failed at /tmp/secret/path"), request);

        assertEquals(400, response.getStatusCode().value());
        assertEquals("Invalid multipart request", response.getBody().getMessage());
    }

    @Test
    void handleDataIntegrity_whenUniqueViolation_shouldReturn409() {
        var ex = new DataIntegrityViolationException("dup", new SQLException("dup", "23505"));

        assertEquals(409, handler.handleDataIntegrity(ex, request).getStatusCode().value());
    }

    @Test
    void handleDataIntegrity_whenNotNullViolation_shouldReturn500() {
        var ex = new DataIntegrityViolationException("null", new SQLException("null value", "23502"));

        assertEquals(500, handler.handleDataIntegrity(ex, request).getStatusCode().value());
    }
}
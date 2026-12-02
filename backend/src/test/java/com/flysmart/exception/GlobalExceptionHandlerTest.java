package com.flysmart.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void shouldReturnNotFoundForResourceNotFoundException() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/flights/99");
        ResponseEntity<ApiErrorResponse> response = handler.handleNotFound(
                new ResourceNotFoundException("Flight not found"),
                request
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().message()).isEqualTo("Flight not found");
        assertThat(response.getBody().path()).isEqualTo("/api/v1/flights/99");
    }

    @Test
    void shouldReturnConflictForOptimisticLockingFailure() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/bookings");
        ResponseEntity<ApiErrorResponse> response = handler.handleOptimisticLock(
                new ObjectOptimisticLockingFailureException("Flight", 1L),
                request
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().message()).contains("concurrently");
    }

    @Test
    void shouldReturnForbiddenForUnauthorizedAction() {
        MockHttpServletRequest request = new MockHttpServletRequest("PATCH", "/api/v1/bookings/FS123456/cancel");
        ResponseEntity<ApiErrorResponse> response = handler.handleUnauthorizedAction(
                new UnauthorizedActionException("Cannot cancel another user's booking"),
                request
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().message()).isEqualTo("Cannot cancel another user's booking");
    }
}

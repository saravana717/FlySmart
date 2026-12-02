package com.flysmart.security;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Test-only controller used to verify SecurityConfig role rules for /api/v1/admin/** and user routes.
 */
@RestController
public class TestRoleController {

    @GetMapping("/api/v1/admin/test-access")
    public ResponseEntity<Map<String, String>> adminAccess() {
        return ResponseEntity.ok(Map.of("access", "admin"));
    }

    @GetMapping("/api/v1/user/test-access")
    public ResponseEntity<Map<String, String>> userAccess() {
        return ResponseEntity.ok(Map.of("access", "user"));
    }
}

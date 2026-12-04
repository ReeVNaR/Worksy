package com.worksy.modules.auth.security;

import com.worksy.modules.auth.config.JwtProperties;
import com.worksy.modules.organization.entity.Department;
import com.worksy.modules.organization.entity.Employee;
import com.worksy.modules.organization.entity.EmployeeStatus;
import com.worksy.modules.organization.entity.Role;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;

import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String TEST_SECRET = "d29ya3N5LXRlc3Qtand0LXNlY3JldC1rZXktMjU2LWJpdHMtbWluaW11bQ==";

    @Test
    void generatesAndValidatesTokenWithExpectedClaims() {
        JwtProperties properties = new JwtProperties();
        properties.setSecret(TEST_SECRET);
        properties.setExpirationSeconds(1800);
        JwtService jwtService = new JwtService(properties);

        Role role = Role.builder().name("ADMIN").build();
        role.setId(1L);
        Department department = Department.builder().name("Engineering").code("ENG").build();
        department.setId(1L);
        Employee employee = Employee.builder()
                .employeeCode("EMP-1")
                .firstName("Ava")
                .lastName("Patel")
                .email("ava@worksy.com")
                .passwordHash("hashed")
                .status(EmployeeStatus.ACTIVE)
                .hireDate(LocalDate.of(2025, 1, 1))
                .department(department)
                .role(role)
                .build();
        employee.setId(42L);

        JwtService.GeneratedToken generated = jwtService.generateToken(new EmployeeUserDetails(employee));
        Jwt decoded = jwtService.parseAndValidate(generated.token());

        assertThat(decoded.getSubject()).isEqualTo("ava@worksy.com");
        assertThat(decoded.getId()).isEqualTo(generated.jti());
        assertThat(decoded.getClaimAsString("role")).isEqualTo("ADMIN");
        assertThat(((Number) decoded.getClaim("empId")).longValue()).isEqualTo(42L);
        assertThatThrownBy(() -> jwtService.parseAndValidate(generated.token() + "tampered"))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void failsFastWhenSecretMissingOrTooShort() {
        JwtProperties empty = new JwtProperties();
        assertThatThrownBy(() -> new JwtService(empty))
                .isInstanceOf(IllegalStateException.class);

        JwtProperties shortSecret = new JwtProperties();
        shortSecret.setSecret("c2hvcnQ=");
        assertThatThrownBy(() -> new JwtService(shortSecret))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void inMemoryBlacklistTracksAndExpiresRevokedTokens() {
        InMemoryTokenBlacklistService blacklist = new InMemoryTokenBlacklistService();
        blacklist.revoke("jti-active", Instant.now().plusSeconds(60));
        blacklist.revoke("jti-expired", Instant.now().minusSeconds(5));

        assertThat(blacklist.isRevoked("jti-active")).isTrue();
        assertThat(blacklist.isRevoked("jti-expired")).isFalse();
        assertThat(blacklist.isRevoked("jti-unknown")).isFalse();
    }
}

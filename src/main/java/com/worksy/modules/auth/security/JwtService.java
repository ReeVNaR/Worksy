package com.worksy.modules.auth.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.nimbusds.jose.proc.SecurityContext;
import com.worksy.modules.auth.config.JwtProperties;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

/**
 * Issues and verifies HS256 JWT access tokens using Spring Security's Nimbus JOSE+JWT integration.
 */
@Service
public class JwtService {

    private static final String ISSUER = "worksy";
    private static final int MIN_KEY_BYTES = 32;

    private final JwtEncoder jwtEncoder;
    private final JwtDecoder jwtDecoder;
    private final long expirationSeconds;

    public JwtService(JwtProperties properties) {
        byte[] keyBytes = decodeAndValidateSecret(properties.getSecret());
        SecretKey secretKey = new SecretKeySpec(keyBytes, "HmacSHA256");
        this.jwtEncoder = new NimbusJwtEncoder(new ImmutableSecret<SecurityContext>(secretKey));
        this.jwtDecoder = NimbusJwtDecoder.withSecretKey(secretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        this.expirationSeconds = properties.getExpirationSeconds() > 0 ? properties.getExpirationSeconds() : 1800;
    }

    public GeneratedToken generateToken(EmployeeUserDetails principal) {
        Instant now = Instant.now();
        Instant expiresAt = now.plusSeconds(expirationSeconds);
        String jti = UUID.randomUUID().toString();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .issuedAt(now)
                .expiresAt(expiresAt)
                .subject(principal.getUsername())
                .id(jti)
                .claim("empId", principal.getId())
                .claim("role", principal.getRoleName())
                .build();

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new GeneratedToken(token, jti, expiresAt, expirationSeconds);
    }

    public Jwt parseAndValidate(String token) {
        return jwtDecoder.decode(token);
    }

    private static byte[] decodeAndValidateSecret(String secret) {
        if (!StringUtils.hasText(secret)) {
            throw new IllegalStateException(
                    "app.security.jwt.secret (JWT_SECRET) must be configured with a Base64-encoded 256-bit key");
        }
        byte[] decoded;
        try {
            decoded = Base64.getDecoder().decode(secret.trim());
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("JWT_SECRET must be valid Base64", ex);
        }
        if (decoded.length < MIN_KEY_BYTES) {
            throw new IllegalStateException("JWT_SECRET must decode to at least 32 bytes (256 bits)");
        }
        return decoded;
    }

    public record GeneratedToken(String token, String jti, Instant expiresAt, long expiresInSeconds) {
    }
}

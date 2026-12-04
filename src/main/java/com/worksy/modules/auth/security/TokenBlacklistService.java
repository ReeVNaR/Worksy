package com.worksy.modules.auth.security;

import java.time.Instant;

/**
 * Tracks invalidated JWT identifiers ({@code jti}) until their natural expiration.
 */
public interface TokenBlacklistService {

    void revoke(String jti, Instant expiresAt);

    boolean isRevoked(String jti);
}

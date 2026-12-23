package com.pulsetel.iot;

import com.pulsetel.iot.security.JwtTokenProvider;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class JwtTokenProviderTest {
    @Test
    void generatesAndParsesBearerToken() {
        JwtTokenProvider provider = new JwtTokenProvider(
                "unit-test-only-signing-key-not-for-deployment-0001", 3600);
        String token = provider.generateToken("admin", "ADMIN");
        assertEquals("admin", provider.username(token));
        assertEquals("ADMIN", provider.role(token));
    }
}

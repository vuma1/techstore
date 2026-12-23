package vn.techstore.identity;

import vn.techstore.identity.AuthDtos.GoogleLoginRequest;
import vn.techstore.identity.GoogleTokenVerifier.GoogleUser;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuthServiceTest {
    private final GoogleTokenVerifier googleVerifier = mock(GoogleTokenVerifier.class);
    private final JwtEncoder jwtEncoder = mock(JwtEncoder.class);

    @Test
    void configReportsConfiguredStatusBasedOnClientId() {
        AuthService unconfigured = new AuthService(googleVerifier, jwtEncoder, "   ");
        assertFalse(unconfigured.config().configured());

        AuthService configured = new AuthService(googleVerifier, jwtEncoder, "12345.apps.googleusercontent.com");
        assertTrue(configured.config().configured());
        assertEquals("12345.apps.googleusercontent.com", configured.config().googleClientId());
    }

    @Test
    void authenticateGoogleRejectsWhenClientIdMissing() {
        AuthService service = new AuthService(googleVerifier, jwtEncoder, "");

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.authenticateGoogle(new GoogleLoginRequest("google-id-token")));
        assertEquals(503, ex.getStatusCode().value());
    }

    @Test
    void authenticateGoogleVerifiesIdTokenAndIssuesInternalJwt() {
        String clientId = "12345.apps.googleusercontent.com";
        AuthService service = new AuthService(googleVerifier, jwtEncoder, clientId);
        when(googleVerifier.verify("google-id-token", clientId)).thenReturn(
                new GoogleUser("user@gmail.com", "Nguyen Van A", "https://lh3.googleusercontent.com/a/avatar"));
        Jwt issued = new Jwt("internal-jwt-123", Instant.now(), Instant.now().plusSeconds(3600),
                Map.of("alg", "HS256"), Map.of("sub", "user@gmail.com"));
        when(jwtEncoder.encode(any())).thenReturn(issued);

        var response = service.authenticateGoogle(new GoogleLoginRequest("google-id-token"));

        assertEquals("internal-jwt-123", response.accessToken());
        assertEquals("user@gmail.com", response.email());
        assertEquals("Nguyen Van A", response.fullName());
        assertEquals("https://lh3.googleusercontent.com/a/avatar", response.picture());
    }

    @Test
    void profileExtractsClaimsDirectlyFromStatelessJwt() {
        AuthService service = new AuthService(googleVerifier, jwtEncoder, "client-id");
        Jwt jwt = new Jwt("token", Instant.now(), Instant.now().plusSeconds(3600),
                Map.of("alg", "HS256"),
                Map.of("sub", "user@gmail.com", "name", "Nguyen Van A", "picture", "https://lh3.googleusercontent.com/a/p"));

        var profile = service.profile(jwt);

        assertEquals("user@gmail.com", profile.email());
        assertEquals("Nguyen Van A", profile.fullName());
        assertEquals("https://lh3.googleusercontent.com/a/p", profile.picture());
    }
}

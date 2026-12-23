package vn.techstore.identity;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Component
public class NimbusGoogleTokenVerifier implements GoogleTokenVerifier {
    private static final Set<String> VALID_ISSUERS = Set.of(
            "https://accounts.google.com",
            "accounts.google.com"
    );

    private final NimbusJwtDecoder googleDecoder;

    public NimbusGoogleTokenVerifier(
            @Value("${app.google.jwk-set-uri:https://www.googleapis.com/oauth2/v3/certs}") String jwkSetUri) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(3));
        requestFactory.setReadTimeout(Duration.ofSeconds(5));
        this.googleDecoder = NimbusJwtDecoder.withJwkSetUri(jwkSetUri)
                .restOperations(new RestTemplate(requestFactory))
                .build();
    }

    @Override
    public GoogleUser verify(String idToken, String expectedClientId) {
        Jwt jwt;
        try {
            jwt = googleDecoder.decode(idToken);
        } catch (JwtException exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "Token Google không hợp lệ hoặc đã hết hạn.", exception);
        }

        String issuer = jwt.getClaimAsString("iss");
        if (issuer == null || !VALID_ISSUERS.contains(issuer)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Nguồn phát hành token Google không hợp lệ.");
        }

        List<String> audience = jwt.getAudience();
        if (audience == null || !audience.contains(expectedClientId)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "Token Google không khớp với GOOGLE_CLIENT_ID của ứng dụng.");
        }

        Instant expiresAt = jwt.getExpiresAt();
        if (expiresAt == null || expiresAt.isBefore(Instant.now().minusSeconds(30))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Phiên xác thực Google đã hết hạn.");
        }

        Boolean emailVerified = jwt.getClaimAsBoolean("email_verified");
        String rawEmail = jwt.getClaimAsString("email");
        if (!Boolean.TRUE.equals(emailVerified) || rawEmail == null || rawEmail.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "Tài khoản Google chưa xác minh địa chỉ email.");
        }

        String email = rawEmail.trim().toLowerCase(Locale.ROOT);
        String name = jwt.getClaimAsString("name");
        if (name == null || name.isBlank()) {
            int atIndex = email.indexOf('@');
            name = atIndex > 0 ? email.substring(0, atIndex) : email;
        } else {
            name = name.trim();
        }
        String picture = jwt.getClaimAsString("picture");
        if (picture != null && !picture.startsWith("https://")) {
            picture = null;
        }
        return new GoogleUser(email, name, picture);
    }
}

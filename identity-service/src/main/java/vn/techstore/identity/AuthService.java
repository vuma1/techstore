package vn.techstore.identity;

import vn.techstore.identity.AuthDtos.AuthConfigResponse;
import vn.techstore.identity.AuthDtos.AuthResponse;
import vn.techstore.identity.AuthDtos.GoogleLoginRequest;
import vn.techstore.identity.AuthDtos.ProfileResponse;
import vn.techstore.identity.GoogleTokenVerifier.GoogleUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
public class AuthService {
    private static final Duration TOKEN_LIFETIME = Duration.ofHours(8);

    private final GoogleTokenVerifier googleVerifier;
    private final JwtEncoder jwtEncoder;
    private final String googleClientId;

    public AuthService(GoogleTokenVerifier googleVerifier,
                       JwtEncoder jwtEncoder,
                       @Value("${app.google.client-id:}") String googleClientId) {
        this.googleVerifier = googleVerifier;
        this.jwtEncoder = jwtEncoder;
        this.googleClientId = googleClientId == null ? "" : googleClientId.trim();
    }

    public AuthConfigResponse config() {
        return new AuthConfigResponse(googleClientId, !googleClientId.isBlank());
    }

    public AuthResponse authenticateGoogle(GoogleLoginRequest request) {
        if (googleClientId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Chưa cấu hình GOOGLE_CLIENT_ID trên máy chủ. Hãy thêm GOOGLE_CLIENT_ID vào file .env rồi khởi động lại.");
        }
        GoogleUser user = googleVerifier.verify(request.credential().trim(), googleClientId);
        return issueToken(user);
    }

    public ProfileResponse profile(Jwt jwt) {
        String email = jwt.getSubject();
        String name = jwt.getClaimAsString("name");
        String picture = jwt.getClaimAsString("picture");
        return new ProfileResponse(email, name != null ? name : email, picture);
    }

    private AuthResponse issueToken(GoogleUser user) {
        Instant now = Instant.now();
        JwtClaimsSet.Builder claimsBuilder = JwtClaimsSet.builder()
                .issuer("techstore-auth")
                .issuedAt(now)
                .expiresAt(now.plus(TOKEN_LIFETIME))
                .subject(user.email())
                .claim("roles", List.of("USER"))
                .claim("name", user.fullName());
        if (user.picture() != null && !user.picture().isBlank()) {
            claimsBuilder.claim("picture", user.picture());
        }
        String token = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claimsBuilder.build())).getTokenValue();
        return new AuthResponse(token, "Bearer", TOKEN_LIFETIME.toSeconds(),
                user.email(), user.fullName(), user.picture());
    }
}

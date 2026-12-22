package vn.techstore.identity;

import vn.techstore.identity.AuthDtos.AuthResponse;
import vn.techstore.identity.AuthDtos.ChangePasswordRequest;
import vn.techstore.identity.AuthDtos.LoginRequest;
import vn.techstore.identity.AuthDtos.ProfileResponse;
import vn.techstore.identity.AuthDtos.RegisterRequest;
import vn.techstore.identity.AuthDtos.UpdateProfileRequest;
import vn.techstore.identity.AdminUserDtos.RoleChangeRequest;
import vn.techstore.identity.AdminUserDtos.UserSummary;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class AuthService {
    private static final Duration TOKEN_LIFETIME = Duration.ofHours(8);

    private final UserAccountRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;

    public AuthService(UserAccountRepository users, PasswordEncoder passwordEncoder, JwtEncoder jwtEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
    }

    public AuthResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists.");
        }
        UserAccount user = users.save(new UserAccount(
                email, passwordEncoder.encode(request.password()), request.fullName().trim(), "USER"));
        return issueToken(user);
    }

    public AuthResponse login(LoginRequest request) {
        UserAccount user = users.findByEmailIgnoreCase(request.email().trim())
                .filter(account -> passwordEncoder.matches(request.password(), account.getPasswordHash()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password."));
        return issueToken(user);
    }

    public List<UserSummary> listUsers() {
        return users.findAllByOrderByCreatedAtDesc().stream().map(UserSummary::from).toList();
    }

    public ProfileResponse profile(String email) {
        UserAccount user = users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
        return ProfileResponse.from(user);
    }

    public ProfileResponse updateProfile(String email, UpdateProfileRequest request) {
        UserAccount user = users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
        user.setFullName(request.fullName().trim());
        return ProfileResponse.from(users.save(user));
    }

    public void changePassword(String email, ChangePasswordRequest request) {
        UserAccount user = users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect.");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "New password must be different from the current password.");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        users.save(user);
    }

    public UserSummary changeRole(long userId, RoleChangeRequest request, String actingEmail) {
        String newRole = request.role().toUpperCase(Locale.ROOT);
        if (!Set.of("USER", "ADMIN").contains(newRole)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Role must be USER or ADMIN.");
        }
        UserAccount user = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
        if (user.getRole().equals(newRole)) {
            return UserSummary.from(user);
        }
        if (user.getEmail().equalsIgnoreCase(actingEmail) && "USER".equals(newRole)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You cannot remove your own administrator role.");
        }
        if ("ADMIN".equals(user.getRole()) && "USER".equals(newRole) && users.countByRole("ADMIN") <= 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The last administrator cannot be demoted.");
        }
        user.setRole(newRole);
        return UserSummary.from(users.save(user));
    }

    private AuthResponse issueToken(UserAccount user) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("techstore-auth")
                .issuedAt(now)
                .expiresAt(now.plus(TOKEN_LIFETIME))
                .subject(user.getEmail())
                .claim("roles", List.of(user.getRole()))
                .claim("name", user.getFullName())
                .build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return new AuthResponse(token, "Bearer", TOKEN_LIFETIME.toSeconds(),
                user.getEmail(), user.getFullName(), user.getRole());
    }
}

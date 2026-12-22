package vn.techstore.identity;

import vn.techstore.identity.AdminUserDtos.RoleChangeRequest;
import vn.techstore.identity.AuthDtos.ChangePasswordRequest;
import vn.techstore.identity.AuthDtos.RegisterRequest;
import vn.techstore.identity.AuthDtos.UpdateProfileRequest;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthServiceTest {
    private final UserAccountRepository users = mock(UserAccountRepository.class);
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final JwtEncoder jwtEncoder = mock(JwtEncoder.class);
    private final AuthService service = new AuthService(users, passwordEncoder, jwtEncoder);

    @Test
    void registerNormalizesEmailAndIssuesToken() {
        when(users.existsByEmailIgnoreCase("user@example.com")).thenReturn(false);
        when(users.save(any(UserAccount.class))).thenAnswer(inv -> inv.getArgument(0));
        Jwt fakeJwt = new Jwt("token-123", Instant.now(), Instant.now().plusSeconds(3600),
                Map.of("alg", "HS256"), Map.of("sub", "user@example.com"));
        when(jwtEncoder.encode(any())).thenReturn(fakeJwt);

        var response = service.register(new RegisterRequest("  USER@Example.com ", "Password123!", "  Nguyen Van A "));

        assertEquals("token-123", response.accessToken());
        assertEquals("user@example.com", response.email());
        assertEquals("Nguyen Van A", response.fullName());
        assertEquals("USER", response.role());
    }

    @Test
    void updateProfileChangesFullName() {
        UserAccount account = new UserAccount("user@example.com", passwordEncoder.encode("Secret123!"), "Old Name", "USER");
        when(users.findByEmailIgnoreCase("user@example.com")).thenReturn(Optional.of(account));
        when(users.save(any(UserAccount.class))).thenAnswer(inv -> inv.getArgument(0));

        var profile = service.updateProfile("user@example.com", new UpdateProfileRequest("  New Name  "));

        assertEquals("New Name", profile.fullName());
        verify(users).save(account);
    }

    @Test
    void changePasswordChecksCurrentPasswordAndUpdatesHash() {
        UserAccount account = new UserAccount("user@example.com", passwordEncoder.encode("OldSecret123!"), "User", "USER");
        when(users.findByEmailIgnoreCase("user@example.com")).thenReturn(Optional.of(account));

        ResponseStatusException wrong = assertThrows(ResponseStatusException.class,
                () -> service.changePassword("user@example.com", new ChangePasswordRequest("WrongPass!", "NewSecret123!")));
        assertEquals(400, wrong.getStatusCode().value());

        service.changePassword("user@example.com", new ChangePasswordRequest("OldSecret123!", "NewSecret123!"));
        assertTrue(passwordEncoder.matches("NewSecret123!", account.getPasswordHash()));
    }

    @Test
    void changeRolePreventsAdminSelfDemotion() {
        UserAccount admin = new UserAccount("admin@example.com", "hash", "Admin", "ADMIN");
        when(users.findById(1L)).thenReturn(Optional.of(admin));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.changeRole(1L, new RoleChangeRequest("USER"), "admin@example.com"));

        assertEquals(409, ex.getStatusCode().value());
    }
}

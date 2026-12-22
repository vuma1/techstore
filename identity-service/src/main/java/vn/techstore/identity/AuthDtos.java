package vn.techstore.identity;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class AuthDtos {
    private AuthDtos() {
    }

    public record RegisterRequest(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(min = 8, max = 72) String password,
            @NotBlank @Size(min = 2, max = 100) String fullName) {
    }

    public record LoginRequest(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(max = 72) String password) {
    }

    public record AuthResponse(String accessToken, String tokenType, long expiresIn,
                               String email, String fullName, String role) {
    }

    public record ProfileResponse(Long id, String email, String fullName, String role, Instant createdAt) {
        static ProfileResponse from(UserAccount user) {
            return new ProfileResponse(user.getId(), user.getEmail(), user.getFullName(),
                    user.getRole(), user.getCreatedAt());
        }
    }

    public record UpdateProfileRequest(
            @NotBlank @Size(min = 2, max = 100) String fullName) {
    }

    public record ChangePasswordRequest(
            @NotBlank @Size(max = 72) String currentPassword,
            @NotBlank @Size(min = 8, max = 72) String newPassword) {
    }
}

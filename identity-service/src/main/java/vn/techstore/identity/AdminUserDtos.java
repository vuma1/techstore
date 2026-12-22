package vn.techstore.identity;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import java.time.Instant;

public final class AdminUserDtos {
    private AdminUserDtos() {
    }

    public record RoleChangeRequest(@NotBlank @Pattern(regexp = "USER|ADMIN", flags = Pattern.Flag.CASE_INSENSITIVE) String role) {
    }

    public record UserSummary(Long id, String email, String fullName, String role, Instant createdAt) {
        static UserSummary from(UserAccount user) {
            return new UserSummary(user.getId(), user.getEmail(), user.getFullName(),
                    user.getRole(), user.getCreatedAt());
        }
    }
}

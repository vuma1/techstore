package vn.techstore.identity;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {
    private AuthDtos() {
    }

    public record AuthConfigResponse(String googleClientId, boolean configured) {
    }

    public record GoogleLoginRequest(
            @NotBlank @Size(max = 4096) String credential) {
    }

    public record AuthResponse(String accessToken, String tokenType, long expiresIn,
                               String email, String fullName, String picture) {
    }

    public record ProfileResponse(String email, String fullName, String picture) {
    }
}

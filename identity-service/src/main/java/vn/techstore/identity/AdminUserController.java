package vn.techstore.identity;

import vn.techstore.identity.AdminUserDtos.RoleChangeRequest;
import vn.techstore.identity.AdminUserDtos.UserSummary;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/admin/users")
public class AdminUserController {
    private final AuthService authService;

    public AdminUserController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping
    public List<UserSummary> listUsers() {
        return authService.listUsers();
    }

    @PatchMapping("/{id}/role")
    public UserSummary changeRole(@PathVariable long id, @Valid @RequestBody RoleChangeRequest request,
                                  @AuthenticationPrincipal Jwt jwt) {
        return authService.changeRole(id, request, jwt.getSubject());
    }
}

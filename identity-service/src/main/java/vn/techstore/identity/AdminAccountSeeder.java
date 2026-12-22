package vn.techstore.identity;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Locale;

@Configuration
public class AdminAccountSeeder {
    @Bean
    CommandLineRunner seedAdmin(UserAccountRepository users, PasswordEncoder passwordEncoder,
                                @Value("${app.admin.email:}") String email,
                                @Value("${app.admin.password:}") String password) {
        return args -> {
            if (email.isBlank() && password.isBlank()) {
                return;
            }
            if (email.isBlank() || password.isBlank() || password.length() < 12) {
                throw new IllegalStateException("Set both APP_ADMIN_EMAIL and APP_ADMIN_PASSWORD; the password must be at least 12 characters.");
            }
            String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
            if (!users.existsByEmailIgnoreCase(normalizedEmail)) {
                users.save(new UserAccount(normalizedEmail, passwordEncoder.encode(password),
                        "TechStore Admin", "ADMIN"));
            }
        };
    }
}

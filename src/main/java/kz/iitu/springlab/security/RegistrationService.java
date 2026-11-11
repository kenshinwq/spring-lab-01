package kz.iitu.springlab.security;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

/**
 * Variant 2: Self-registration service. Hashes passwords with BCrypt before persisting and rejects duplicate usernames.
 */
@Service
public class RegistrationService {

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;

    public RegistrationService(AppUserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public AppUser register(String rawUsername, String rawPassword) {
        String normalizedUsername = rawUsername == null ? "" : rawUsername.trim();
        if (users.existsByUsernameIgnoreCase(normalizedUsername)) {
            throw new DuplicateUsernameException(normalizedUsername);
        }

        String hash = passwordEncoder.encode(rawPassword);
        AppUser newUser = new AppUser(normalizedUsername, hash, Set.of("USER"));
        return users.save(newUser);
    }
}

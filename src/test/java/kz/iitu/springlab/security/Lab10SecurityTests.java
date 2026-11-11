package kz.iitu.springlab.security;

import kz.iitu.springlab.catalog.Book;
import kz.iitu.springlab.catalog.BookRepository;
import kz.iitu.springlab.catalog.BookService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.logout;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class Lab10SecurityTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private DatabaseUserDetailsService userDetailsService;

    @Autowired
    private AppUserRepository userRepository;

    @Autowired
    private RegistrationService registrationService;

    @Autowired
    private BookService bookService;

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private long existingBookId() {
        return bookRepository.findAll().stream()
                .map(Book::getId)
                .findFirst()
                .orElseThrow();
    }

    @Test
    void publicEndpointsAreAccessibleWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Sign In")));

        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"_csrf\"")));

        mockMvc.perform(get("/register"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Create Account")))
                .andExpect(content().string(containsString("name=\"_csrf\"")));
    }

    @Test
    void anonymousUserIsRedirectedToLoginForProtectedAndUnknownRoutes() throws Exception {
        mockMvc.perform(get("/books"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        mockMvc.perform(get("/admin"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        mockMvc.perform(get("/nowhere"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void bcryptHashesVerifyAndUseUniqueSalts() {
        String hash1 = passwordEncoder.encode("user123");
        String hash2 = passwordEncoder.encode("user123");

        assertThat(hash1).startsWith("$2a$10$").hasSize(60);
        assertThat(hash2).startsWith("$2a$10$").hasSize(60);
        assertThat(hash1).isNotEqualTo(hash2);
        assertThat(passwordEncoder.matches("user123", hash1)).isTrue();
        assertThat(passwordEncoder.matches("user123", hash2)).isTrue();
        assertThat(passwordEncoder.matches("wrong-pass", hash1)).isFalse();
    }

    @Test
    void flywayV5AppliedAndDatabaseUsersLoadedWithBcryptAndRoles() {
        Integer v5Applied = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE version = '5' AND success = true",
                Integer.class);
        assertThat(v5Applied).isEqualTo(1);

        UserDetails regular = userDetailsService.loadUserByUsername("user");
        assertThat(passwordEncoder.matches("user123", regular.getPassword())).isTrue();
        assertThat(regular.getAuthorities())
                .extracting("authority")
                .containsExactly("ROLE_USER");

        UserDetails admin = userDetailsService.loadUserByUsername("admin");
        assertThat(passwordEncoder.matches("admin123", admin.getPassword())).isTrue();
        assertThat(admin.getAuthorities())
                .extracting("authority")
                .containsExactlyInAnyOrder("ROLE_USER", "ROLE_ADMIN");

        assertThatThrownBy(() -> userDetailsService.loadUserByUsername("missing-user"))
                .isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    void formLoginAndLogoutWorkAgainstDatabaseUsers() throws Exception {
        mockMvc.perform(formLogin("/login").user("user").password("user123"))
                .andExpect(authenticated().withUsername("user").withRoles("USER"))
                .andExpect(redirectedUrl("/"));

        mockMvc.perform(formLogin("/login").user("user").password("wrong"))
                .andExpect(unauthenticated())
                .andExpect(redirectedUrl("/login?error"));

        mockMvc.perform(logout("/logout"))
                .andExpect(unauthenticated())
                .andExpect(redirectedUrl("/?logout"));
    }

    @Test
    @WithMockUser(username = "user", roles = {"USER"})
    void roleUserAccessMatrixEnforced() throws Exception {
        long bookId = existingBookId();

        mockMvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("user")));

        mockMvc.perform(get("/books/" + bookId))
                .andExpect(status().isOk());

        mockMvc.perform(get("/books/new"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/admin"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/nowhere"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/books"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/books/" + bookId + "/delete").with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin", roles = {"USER", "ADMIN"})
    void roleAdminAccessMatrixAndCsrfTokensPresent() throws Exception {
        long bookId = existingBookId();

        mockMvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Add new book")))
                .andExpect(content().string(containsString("name=\"_csrf\"")));

        mockMvc.perform(get("/books/" + bookId))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Delete book")))
                .andExpect(content().string(containsString("name=\"_csrf\"")));

        mockMvc.perform(get("/books/new"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"_csrf\"")));

        mockMvc.perform(get("/admin"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("admin")))
                .andExpect(content().string(containsString("ROLE_ADMIN")));

        mockMvc.perform(get("/nowhere"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin", roles = {"USER", "ADMIN"})
    void csrfMissingReturnsForbiddenAndValidCsrfSucceeds() throws Exception {
        long bookId = existingBookId();

        mockMvc.perform(post("/books/" + bookId + "/delete"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/books/" + bookId + "/delete").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/books"));

        assertThat(bookRepository.findById(bookId)).isEmpty();
    }

    @Test
    @WithMockUser(username = "user", roles = {"USER"})
    void methodSecurityDeniesBookServiceDeleteForRegularUser() {
        long bookId = existingBookId();
        assertThatThrownBy(() -> bookService.delete(bookId))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @WithMockUser(username = "admin", roles = {"USER", "ADMIN"})
    void methodSecurityAllowsBookServiceDeleteForAdmin() {
        long bookId = existingBookId();
        bookService.delete(bookId);
        assertThat(bookRepository.findById(bookId)).isEmpty();
    }

    @Test
    void variant2SelfRegistrationHashesPasswordAssignsUserRoleAndRejectsDuplicates() throws Exception {
        mockMvc.perform(post("/register")
                        .param("username", "student2026")
                        .param("password", "secret123")
                        .param("confirmPassword", "secret123"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("username", "student2026")
                        .param("password", "secret123")
                        .param("confirmPassword", "secret123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/register?registered"));

        AppUser saved = userRepository.findByUsername("student2026").orElseThrow();
        assertThat(saved.getPasswordHash()).startsWith("$2").isNotEqualTo("secret123");
        assertThat(passwordEncoder.matches("secret123", saved.getPasswordHash())).isTrue();
        assertThat(saved.getRoles()).containsExactly("USER");

        mockMvc.perform(formLogin("/login").user("student2026").password("secret123"))
                .andExpect(authenticated().withUsername("student2026").withRoles("USER"));

        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("username", "student2026")
                        .param("password", "another123")
                        .param("confirmPassword", "another123"))
                .andExpect(status().isConflict())
                .andExpect(content().string(containsString("already taken")));

        assertThatThrownBy(() -> registrationService.register("ADMIN", "password123"))
                .isInstanceOf(DuplicateUsernameException.class);
    }
}

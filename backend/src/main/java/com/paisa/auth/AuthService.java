package com.paisa.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.paisa.accounts.Account;
import com.paisa.accounts.AccountRepository;
import com.paisa.common.ApiException;
import com.paisa.common.AuditService;
import com.paisa.common.MailService;
import com.paisa.config.PaisaProperties;
import com.paisa.user.User;
import com.paisa.user.UserRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Locale;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Service
public class AuthService {

    public static final String DEMO_EMAIL = "demo@paisa.app";
    static final int REFRESH_DAYS = 30;

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordResetRepository resets;
    private final AccountRepository accounts;
    private final PasswordEncoder encoder;
    private final MailService mail;
    private final AuditService audit;
    private final PaisaProperties props;
    private final RestClient http;

    public AuthService(UserRepository users, RefreshTokenRepository refreshTokens, PasswordResetRepository resets,
                       AccountRepository accounts, PasswordEncoder encoder, MailService mail, AuditService audit,
                       PaisaProperties props, RestClient.Builder http) {
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.resets = resets;
        this.accounts = accounts;
        this.encoder = encoder;
        this.mail = mail;
        this.audit = audit;
        this.props = props;
        this.http = http.build();
    }

    @Transactional
    public User register(String name, String email, String password) {
        String address = clean(email);
        if (users.existsByEmail(address)) {
            throw new ApiException(409, "An account with this email already exists. Log in instead.");
        }
        User u = new User();
        u.setName(name.trim());
        u.setEmail(address);
        u.setPasswordHash(encoder.encode(password));
        return create(u);
    }

    /** The first real person to sign up looks after the admin pages. */
    private User create(User u) {
        if (users.countByEmailNot(DEMO_EMAIL) == 0 && !DEMO_EMAIL.equals(u.getEmail())) {
            u.setRole("ADMIN");
        }
        User saved = users.save(u);
        Account cash = new Account();
        cash.setUserId(saved.getId());
        cash.setName("Cash");
        cash.setType("CASH");
        cash.setOpeningBalance(BigDecimal.ZERO);
        accounts.save(cash);
        audit.record(saved.getId(), "REGISTERED");
        return saved;
    }

    public User login(String email, String password) {
        User u = users.findByEmail(clean(email)).orElse(null);
        if (u == null || u.getPasswordHash() == null || !encoder.matches(password, u.getPasswordHash())) {
            throw new ApiException(401, "The email or password is not right.");
        }
        audit.record(u.getId(), "LOGIN");
        return u;
    }

    public User demo() {
        if (!props.demo()) {
            throw ApiException.notFound("The demo account");
        }
        return users.findByEmail(DEMO_EMAIL).orElseThrow(() -> ApiException.notFound("The demo account"));
    }

    @Transactional
    public User google(String idToken) {
        if (!props.googleEnabled()) {
            throw ApiException.badRequest("Google login is not set up.");
        }
        JsonNode info;
        try {
            info = http.get().uri("https://oauth2.googleapis.com/tokeninfo?id_token={token}", idToken)
                    .retrieve().body(JsonNode.class);
        } catch (RestClientException e) {
            throw new ApiException(401, "Google could not confirm this login. Try again.");
        }
        if (info == null || !props.googleClientId().equals(info.path("aud").asText())
                || !"true".equals(info.path("email_verified").asText())) {
            throw new ApiException(401, "Google could not confirm this login. Try again.");
        }
        String googleId = info.path("sub").asText();
        String email = clean(info.path("email").asText());
        User known = users.findByGoogleId(googleId).orElse(null);
        if (known != null) {
            return known;
        }
        User sameEmail = users.findByEmail(email).orElse(null);
        if (sameEmail != null) {
            // Emails are not verified at sign-up, so drop any password set by whoever registered this address first.
            sameEmail.setGoogleId(googleId);
            sameEmail.setPasswordHash(null);
            refreshTokens.deleteByUserId(sameEmail.getId());
            return users.save(sameEmail);
        }
        User u = new User();
        u.setGoogleId(googleId);
        u.setEmail(email);
        String name = info.path("name").asText("");
        u.setName(name.isBlank() ? email.substring(0, email.indexOf('@')) : name);
        return create(u);
    }

    public String startSession(User user) {
        String token = Tokens.create();
        RefreshToken row = new RefreshToken();
        row.setUserId(user.getId());
        row.setTokenHash(Tokens.hash(token));
        row.setExpiresAt(LocalDateTime.now().plusDays(REFRESH_DAYS));
        refreshTokens.save(row);
        return token;
    }

    /** Swaps a refresh token for its owner. The old token works for one more minute, so two open tabs do not clash. */
    @Transactional
    public User refresh(String token) {
        RefreshToken row = token == null ? null : refreshTokens.findByTokenHash(Tokens.hash(token)).orElse(null);
        if (row == null || row.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new ApiException(401, "Please log in again.");
        }
        LocalDateTime soon = LocalDateTime.now().plusMinutes(1);
        if (row.getExpiresAt().isAfter(soon)) {
            row.setExpiresAt(soon);
            refreshTokens.save(row);
        }
        return users.findById(row.getUserId()).orElseThrow(() -> new ApiException(401, "Please log in again."));
    }

    @Transactional
    public void logout(String token) {
        if (token != null) {
            refreshTokens.findByTokenHash(Tokens.hash(token)).ifPresent(refreshTokens::delete);
        }
    }

    /** Says nothing about whether the email exists, so nobody can use it to find out who has an account. */
    @Transactional
    public void forgot(String email) {
        users.findByEmail(clean(email)).ifPresent(u -> {
            if (DEMO_EMAIL.equals(u.getEmail())) {
                return;
            }
            String token = Tokens.create();
            resets.deleteByUserId(u.getId());
            PasswordReset row = new PasswordReset();
            row.setUserId(u.getId());
            row.setTokenHash(Tokens.hash(token));
            row.setExpiresAt(LocalDateTime.now().plusMinutes(30));
            resets.save(row);
            mail.send(u.getEmail(), "Reset your Paisa password",
                    "Hello " + u.getName() + ",\n\nOpen this link within 30 minutes to choose a new password:\n"
                            + props.appUrl() + "/reset?token=" + token
                            + "\n\nIf you did not ask for this, ignore this email.");
        });
    }

    @Transactional
    public void reset(String token, String password) {
        PasswordReset row = resets.findByTokenHash(Tokens.hash(token)).orElse(null);
        if (row == null || row.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw ApiException.badRequest("This link has expired. Ask for a new one.");
        }
        User u = users.findById(row.getUserId()).orElseThrow(() -> ApiException.notFound("The account"));
        u.setPasswordHash(encoder.encode(password));
        users.save(u);
        resets.deleteByUserId(u.getId());
        refreshTokens.deleteByUserId(u.getId());
        audit.record(u.getId(), "PASSWORD_RESET");
    }

    public void changePassword(User u, String current, String next) {
        if (DEMO_EMAIL.equals(u.getEmail())) {
            throw ApiException.badRequest("The demo account keeps its password. Create your own account to set one.");
        }
        if (u.getPasswordHash() != null) {
            requirePassword(u, current);
        }
        u.setPasswordHash(encoder.encode(next));
        users.save(u);
        audit.record(u.getId(), "PASSWORD_CHANGED");
    }

    public void requirePassword(User u, String password) {
        if (password == null || !encoder.matches(password, u.getPasswordHash())) {
            throw ApiException.badRequest("Your current password is not right.");
        }
    }

    @Scheduled(cron = "0 30 3 * * *", zone = "Asia/Kolkata")
    @Transactional
    public void removeExpiredTokens() {
        refreshTokens.deleteByExpiresAtBefore(LocalDateTime.now());
    }

    private static String clean(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}

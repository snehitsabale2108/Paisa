package com.paisa.auth;

import com.paisa.common.MailService;
import com.paisa.common.RateLimiter;
import com.paisa.config.PaisaProperties;
import com.paisa.user.User;
import com.paisa.user.UserView;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final String COOKIE = "paisa_refresh";

    private final AuthService auth;
    private final JwtService jwt;
    private final RateLimiter limiter;
    private final PaisaProperties props;
    private final MailService mail;

    public AuthController(AuthService auth, JwtService jwt, RateLimiter limiter, PaisaProperties props, MailService mail) {
        this.auth = auth;
        this.jwt = jwt;
        this.limiter = limiter;
        this.props = props;
        this.mail = mail;
    }

    public record RegisterInput(
            @NotBlank(message = "Enter your name.") @Size(max = 80, message = "Use a shorter name.") String name,
            @NotBlank(message = "Enter your email.") @Email(message = "This email does not look right.") String email,
            @NotBlank(message = "Choose a password.")
            @Size(min = 8, max = 72, message = "Use 8 to 72 characters.") String password) {
    }

    public record LoginInput(@NotBlank(message = "Enter your email.") String email,
                             @NotBlank(message = "Enter your password.") String password) {
    }

    public record ForgotInput(@NotBlank(message = "Enter your email.") String email) {
    }

    public record ResetInput(@NotBlank(message = "This link is not complete.") String token,
                             @NotBlank(message = "Choose a password.")
                             @Size(min = 8, max = 72, message = "Use 8 to 72 characters.") String password) {
    }

    public record GoogleInput(@NotBlank(message = "Google did not send a login.") String credential) {
    }

    public record Session(String accessToken, UserView user) {
    }

    /** Tells the login page which options to show. */
    @GetMapping("/config")
    public Map<String, Object> config() {
        Map<String, Object> c = new LinkedHashMap<>();
        c.put("demo", props.demo());
        c.put("googleClientId", props.googleEnabled() ? props.googleClientId() : null);
        c.put("email", mail.enabled());
        return c;
    }

    @PostMapping("/register")
    public ResponseEntity<Session> register(@Valid @RequestBody RegisterInput in, HttpServletRequest req) {
        limiter.check("register:" + req.getRemoteAddr(), 10, 15);
        return start(auth.register(in.name(), in.email(), in.password()));
    }

    @PostMapping("/login")
    public ResponseEntity<Session> login(@Valid @RequestBody LoginInput in, HttpServletRequest req) {
        limiter.check("login:" + req.getRemoteAddr() + ":" + in.email().toLowerCase(), 8, 10);
        return start(auth.login(in.email(), in.password()));
    }

    @PostMapping("/demo")
    public ResponseEntity<Session> demo() {
        return start(auth.demo());
    }

    @PostMapping("/google")
    public ResponseEntity<Session> google(@Valid @RequestBody GoogleInput in, HttpServletRequest req) {
        limiter.check("google:" + req.getRemoteAddr(), 20, 10);
        return start(auth.google(in.credential()));
    }

    @PostMapping("/refresh")
    public ResponseEntity<Session> refresh(@CookieValue(name = COOKIE, required = false) String token) {
        return start(auth.refresh(token));
    }

    @PostMapping("/logout")
    public ResponseEntity<Map<String, String>> logout(@CookieValue(name = COOKIE, required = false) String token) {
        auth.logout(token);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO))
                .body(Map.of("message", "Logged out."));
    }

    @PostMapping("/forgot")
    public Map<String, String> forgot(@Valid @RequestBody ForgotInput in, HttpServletRequest req) {
        limiter.check("forgot:" + req.getRemoteAddr(), 5, 15);
        auth.forgot(in.email());
        return Map.of("message", "If this email has an account, a reset link is on its way.");
    }

    @PostMapping("/reset")
    public Map<String, String> reset(@Valid @RequestBody ResetInput in, HttpServletRequest req) {
        limiter.check("reset:" + req.getRemoteAddr(), 10, 15);
        auth.reset(in.token(), in.password());
        return Map.of("message", "Password changed. Log in with the new one.");
    }

    private ResponseEntity<Session> start(User user) {
        String refresh = auth.startSession(user);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie(refresh, Duration.ofDays(AuthService.REFRESH_DAYS)))
                .body(new Session(jwt.create(user), UserView.of(user)));
    }

    private String cookie(String value, Duration age) {
        return ResponseCookie.from(COOKIE, value).httpOnly(true).secure(props.secureCookies()).sameSite("Strict")
                .path("/api/auth").maxAge(age).build().toString();
    }
}

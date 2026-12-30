package com.paisa.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Everything under "paisa:" in application.yml. */
@ConfigurationProperties(prefix = "paisa")
public record PaisaProperties(
        String appUrl,
        String jwtSecret,
        boolean secureCookies,
        boolean demo,
        String uploadDir,
        String mlUrl,
        String mlKey,
        String aiUrl,
        String aiModel,
        String aiKey,
        String googleClientId,
        String mailFrom) {

    public boolean aiEnabled() {
        return aiUrl != null && !aiUrl.isBlank() && aiModel != null && !aiModel.isBlank();
    }

    public boolean googleEnabled() {
        return googleClientId != null && !googleClientId.isBlank();
    }
}

package com.paisa.user;

public record UserView(Long id, String name, String email, String role, String currency, String language,
                       boolean emailReminders, boolean hasPassword) {

    public static UserView of(User u) {
        return new UserView(u.getId(), u.getName(), u.getEmail(), u.getRole(), u.getCurrency(), u.getLanguage(),
                u.isEmailReminders(), u.getPasswordHash() != null);
    }
}

package ru.kpk.authservice.service;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

public final class Accounts {
    private Accounts() {}

    public static String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    public static boolean validEmail(String email) {
        return email.length() <= 254 && email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+");
    }

    public static boolean validPassword(String password) {
        return password != null && password.length() >= 8 && password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }
}

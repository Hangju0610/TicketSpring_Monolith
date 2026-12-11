package com.TicketSpring_Monolith.member;

import jakarta.persistence.Embeddable;
import org.springframework.security.crypto.password.PasswordEncoder;

@Embeddable
public class PasswordVO {
    private final String password;

    public PasswordVO(String password, PasswordEncoder passwordEncoder) {
        if (!validPassword(password)) {
            throw new IllegalArgumentException("INVALID_REQUEST");
        }
        this.password = passwordEncoder.encode(password);
    }

    private boolean validPassword(String password) {
        return password != null && password.length() >= 8 && password.length() <= 24
                && password.matches("^(?=.*[0-9])(?=.*[!@#$%^&*()_+\\-=\\[\\]{};':\"\\\\|,.<>\\/?]).+$");
    }
}

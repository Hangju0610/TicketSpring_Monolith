package com.TicketSpring_Monolith.member;

import jakarta.persistence.*;

import java.lang.reflect.Member;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.regex.Pattern;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "members")
public class MemberEntity {

    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?)+$");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    @Embedded
    @Column(name = "password", nullable = false)
    private PasswordVO password;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private ZonedDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private ZonedDateTime updatedAt;

    public MemberEntity(String email, PasswordVO password) {
        this.email = email;
        this.password = password;
    }

    private boolean validEmail(String email) {
        // 골뱅이 하나 포함
        // 이메일의 형태이어야 한다.
        return email != null
                && email.length() <= 255
                && email.chars().filter(c -> c == '@').count() == 1
                && EMAIL.matcher(email).matches();
    }
}

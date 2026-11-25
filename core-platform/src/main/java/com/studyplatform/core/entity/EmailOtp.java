package com.studyplatform.core.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

/**
 * A one-time code emailed to confirm ownership of an address.
 *
 * <p>Only a hash of the code is stored. A database leak should not hand an attacker
 * live verification codes, and nothing ever needs to read a code back — verification
 * only compares hashes.
 *
 * <p>{@code attempts} is tracked per code so a six-digit secret cannot be brute-forced:
 * a million guesses is trivial for a script, so a code is burned after a small number
 * of wrong tries.
 */
@Entity
@Table(name = "email_otps")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EmailOtp {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    /** Denormalised so a code can be looked up before the account is trusted. */
    @Column(nullable = false)
    private String email;

    @Column(nullable = false)
    private String codeHash;

    @Column(nullable = false)
    private Instant expiresAt;

    private Instant consumedAt;

    @Column(nullable = false)
    @Builder.Default
    private int attempts = 0;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private com.studyplatform.core.enums.OtpPurpose purpose =
            com.studyplatform.core.enums.OtpPurpose.VERIFY_EMAIL;

    @CreationTimestamp
    @Column(updatable = false)
    private Instant createdAt;

    public boolean isExpired() {
        return Instant.now().isAfter(expiresAt);
    }

    public boolean isConsumed() {
        return consumedAt != null;
    }

    public boolean isUsable() {
        return !isConsumed() && !isExpired();
    }
}

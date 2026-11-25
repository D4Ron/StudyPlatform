package com.studyplatform.core.entity;

import com.studyplatform.core.enums.AccountType;
import com.studyplatform.core.enums.EducationLevel;
import com.studyplatform.core.enums.RegistrationMode;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String firstName;

    @Column(nullable = false)
    private String lastName;

    @Column(nullable = false, unique = true)
    private String email;

    /**
     * Null for an account created through Google, which has no password and never will.
     *
     * <p>A sentinel string would also stop anyone signing in, but it would claim a
     * credential exists — and the difference shows up in what we can tell the person.
     * Null lets {@code login} say "you signed in with Google, use that button" instead
     * of "invalid email or password" for a password that was never set.
     */
    private String passwordHash;

    /**
     * Google's {@code sub} claim: stable for the life of that Google account.
     *
     * <p>Returning users are matched on this rather than on their email, because a
     * Google account's email can change — and matching on email alone would hand this
     * account to whoever holds that address next.
     */
    @Column(unique = true)
    private String googleSubject;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AccountType accountType;

    @Enumerated(EnumType.STRING)
    private EducationLevel educationLevel;

    @Enumerated(EnumType.STRING)
    private RegistrationMode registrationMode;

    // Comma-separated preference domains (extensible, not a fixed enum)
    // e.g. "COMPUTER_SCIENCE,MATHEMATICS"
    private String preferenceDomains;

    // Path the user chose to monitor on their device
    private String monitoredFolder;

    // Free-text learning objectives
    @Column(columnDefinition = "TEXT")
    private String objectives;

    /**
     * False until the user confirms the OTP emailed at registration. Unverified
     * accounts exist but cannot log in, so a typo'd or someone else's address never
     * yields a usable session.
     */
    @Column(nullable = false)
    @Builder.Default
    private boolean emailVerified = false;

    @CreationTimestamp
    @Column(updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    private Instant updatedAt;

    /**
     * Sessions issued before this instant are no longer honoured.
     *
     * <p>Access tokens are stateless and last a day, refresh tokens a week, so without
     * this a changed password changed nothing about who was signed in: an old or stolen
     * session kept working for up to seven days after the password that issued it.
     */
    private Instant credentialsChangedAt;

    /** Set when the account was deleted; the row remains, stripped, so shared work keeps an author. */
    private Instant deletedAt;

    public String getFullName() {
        return firstName + " " + lastName;
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }

    /**
     * Ends every session issued until now.
     *
     * <p>Truncated to the second because that is the precision a JWT's issued-at claim
     * carries. A token issued in the same second as the revocation therefore survives it
     * — which is what lets the request that changed the password hand back a fresh
     * session that works.
     */
    public void revokeSessions() {
        this.credentialsChangedAt = Instant.now().truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
    }
}

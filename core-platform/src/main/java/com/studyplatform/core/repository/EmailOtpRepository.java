package com.studyplatform.core.repository;

import com.studyplatform.core.entity.EmailOtp;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface EmailOtpRepository extends JpaRepository<EmailOtp, java.util.UUID> {

    /** The most recent still-usable code for an address, if any. */
    @Query("SELECT o FROM EmailOtp o WHERE o.email = :email AND o.purpose = :purpose "
            + "AND o.consumedAt IS NULL AND o.expiresAt > :now ORDER BY o.createdAt DESC LIMIT 1")
    Optional<EmailOtp> findActiveByEmail(@Param("email") String email,
                                         @Param("purpose") com.studyplatform.core.enums.OtpPurpose purpose,
                                         @Param("now") Instant now);

    /** How many codes were issued to an address recently — drives send rate limiting. */
    @Query("SELECT COUNT(o) FROM EmailOtp o WHERE o.email = :email AND o.createdAt > :since")
    long countIssuedSince(@Param("email") String email, @Param("since") Instant since);

    /**
     * Invalidates any outstanding codes for an address. Issuing a new code must retire
     * the old ones, otherwise every code ever sent stays valid until it expires.
     */
    @Modifying
    @Query("UPDATE EmailOtp o SET o.consumedAt = :now WHERE o.email = :email "
            + "AND o.purpose = :purpose AND o.consumedAt IS NULL")
    void consumeAllForEmail(@Param("email") String email,
                            @Param("purpose") com.studyplatform.core.enums.OtpPurpose purpose,
                            @Param("now") Instant now);

    /** Every code ever issued to an account, for when the account is deleted. */
    @Modifying
    @Query("DELETE FROM EmailOtp o WHERE o.user.id = :userId")
    void deleteByUserId(@Param("userId") java.util.UUID userId);

    @Modifying
    @Query("DELETE FROM EmailOtp o WHERE o.expiresAt < :cutoff")
    int deleteExpiredBefore(@Param("cutoff") Instant cutoff);
}

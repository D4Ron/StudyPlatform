package com.studyplatform.core.dto.auth;

import com.studyplatform.core.enums.AccountType;
import lombok.Builder;
import lombok.Data;

/**
 * Returned by {@code POST /api/auth/register}. Mirrors {@code RegistrationResponse} in
 * {@code core/models/auth.models.ts}.
 *
 * <p>Deliberately carries no tokens: registration creates an unverified account, and
 * the session is only established once the emailed code is confirmed.
 */
@Data
@Builder
public class RegistrationResponse {
    private String email;
    private AccountType accountType;
    private boolean requiresVerification;
    private String message;
}

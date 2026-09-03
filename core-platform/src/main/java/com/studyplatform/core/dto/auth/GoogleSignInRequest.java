package com.studyplatform.core.dto.auth;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * What the client sends after Google hands it an ID token.
 *
 * <p>Only the token — no email, no name, no account type. Anything the client asserted
 * about itself would be unverified, and the token already carries the verified version
 * of all of it.
 */
@Data
public class GoogleSignInRequest {

    @NotBlank(message = "A Google ID token is required")
    private String idToken;

    /**
     * Optional. Someone following a group invite link who chooses Google instead of
     * email should still land in that group.
     */
    private String groupInviteCode;
}

package com.studyplatform.core.dto.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/** Mirrors {@code VerifyOtpRequest} in {@code core/models/auth.models.ts}. */
@Data
public class VerifyOtpRequest {

    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email format")
    private String email;

    @NotBlank(message = "Code is required")
    @Pattern(regexp = "\\d{6}", message = "The code is 6 digits")
    private String code;

    /**
     * Carried through from registration. The group join happens here rather than at
     * registration so an unverified account never appears in someone's group.
     */
    private String groupInviteCode;
}

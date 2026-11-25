package com.studyplatform.core.dto.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Changing the password while signed in. The current one is required: a session left
 * open on a shared computer must not be enough to lock the owner out of their account.
 */
@Data
public class ChangePasswordRequest {
    @NotBlank(message = "Saisissez votre mot de passe actuel.")
    private String currentPassword;

    @NotBlank(message = "Saisissez un nouveau mot de passe.")
    @Size(min = 8, message = "Le nouveau mot de passe doit contenir au moins 8 caractères.")
    private String newPassword;
}

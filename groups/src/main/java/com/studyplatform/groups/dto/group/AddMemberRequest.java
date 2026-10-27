package com.studyplatform.groups.dto.group;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class AddMemberRequest {
    @NotBlank(message = "Saisissez une adresse e-mail.")
    @Email(message = "Cette adresse e-mail n'est pas valide.")
    private String email;
}

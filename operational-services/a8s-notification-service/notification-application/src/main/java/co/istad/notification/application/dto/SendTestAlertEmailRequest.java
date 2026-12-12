package co.istad.notification.application.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record SendTestAlertEmailRequest(
        @NotBlank @Email String toEmail,
        String clusterName,
        String clusterMode
) {
}

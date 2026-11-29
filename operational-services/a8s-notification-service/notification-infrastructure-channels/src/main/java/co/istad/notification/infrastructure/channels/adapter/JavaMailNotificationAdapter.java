package co.istad.notification.infrastructure.channels.adapter;

import co.istad.notification.service.port.output.EmailNotificationPort;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class JavaMailNotificationAdapter implements EmailNotificationPort {

    private final JavaMailSender mailSender;

    @Override
    public void sendEmail(String toEmail, String subject, String contentHtml) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom("noreply@a8s.internal");
            helper.setTo(toEmail);
            helper.setSubject(subject);
            helper.setText(contentHtml, true);
            mailSender.send(message);
            log.info("Email notification successfully sent to: {}", toEmail);
        } catch (Exception e) {
            log.error("Failed to dispatch email to: {}", toEmail, e);
        }
    }
}

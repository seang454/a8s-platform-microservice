package co.istad.notification.service.port.output;

public interface EmailNotificationPort {
    void sendEmail(String toEmail, String subject, String contentHtml);
}

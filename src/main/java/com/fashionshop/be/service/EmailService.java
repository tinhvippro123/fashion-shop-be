package com.fashionshop.be.service;

import com.fashionshop.be.domain.entity.ContactMessage;
import com.fashionshop.be.domain.entity.Order;
import com.fashionshop.be.domain.enums.OrderStatus;
import com.fashionshop.be.event.OrderStatusChangedEvent;
import jakarta.annotation.PreDestroy;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Infrastructure Adapter implementing EmailSender (GoF Adapter, Observer & SOLID SRP/DIP):
 * Manages asynchronous SMTP delivery and listens to OrderStatusChangedEvent while delegating
 * HTML markup generation to EmailTemplateBuilder.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class EmailService implements EmailSender {

    private final EmailTemplateBuilder templateBuilder;

    @Autowired(required = false)
    private JavaMailSender mailSender;

    @Value("${spring.mail.username:}")
    private String fromEmail;

    private final ExecutorService mailExecutor = Executors.newFixedThreadPool(4, r -> {
        Thread thread = new Thread(r, "luxe-mail-sender");
        thread.setDaemon(true);
        return thread;
    });

    @PreDestroy
    public void shutdown() {
        mailExecutor.shutdown();
    }

    public boolean isSmtpConfigured() {
        return mailSender != null && fromEmail != null && !fromEmail.isBlank();
    }

    @Override
    public boolean sendOtpEmail(String toEmail, String otpCode, String actionTitle, String actionDesc) {
        log.info("[LUXE EMAIL OTP] Đã phát sinh mã {} cho {} là: {}", actionTitle, toEmail, otpCode);

        if (!isSmtpConfigured()) {
            log.info("[LUXE EMAIL] Chưa cấu hình spring.mail.username hoặc đang chạy TEST, mô phỏng phát sinh OTP: {}", otpCode);
            return false;
        }
        if (isInternalTestEmail(toEmail)) {
            log.info("[LUXE EMAIL] Bỏ qua gửi SMTP thực tế cho domain test nội bộ: {}", toEmail);
            return true;
        }

        String subject = "[LUXE Fashion] " + actionTitle + " - Mã OTP: " + otpCode;
        String htmlContent = templateBuilder.buildOtpHtml(toEmail, otpCode, actionTitle, actionDesc);
        sendHtmlAsync(toEmail, subject, htmlContent, "OTP");
        return true;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onOrderStatusChanged(OrderStatusChangedEvent event) {
        if (event != null && event.newStatus() == OrderStatus.COMPLETED) {
            try {
                sendOrderCompletedEmail(event.order());
            } catch (Exception ex) {
                log.error("[LUXE EMAIL] Lỗi khi xử lý sự kiện gửi email đơn hoàn tất: {}", ex.getMessage());
            }
        }
    }

    @Override
    public boolean sendOrderCompletedEmail(Order order) {
        if (order == null) {
            return false;
        }

        String toEmail = order.getRecipientEmail();
        if ((toEmail == null || toEmail.isBlank()) && order.getUser() != null) {
            toEmail = order.getUser().getEmail();
        }
        if (toEmail == null || toEmail.isBlank()) {
            log.info("[LUXE EMAIL] Đơn hàng {} không có email người nhận, bỏ qua gửi email", order.getOrderCode());
            return false;
        }

        String recipientEmail = toEmail.trim();
        String orderCode = order.getOrderCode() != null ? order.getOrderCode() : ("#" + order.getId());
        log.info("[LUXE EMAIL] Chuẩn bị gửi email giao hàng thành công đơn {} tới {}", orderCode, recipientEmail);

        if (!isSmtpConfigured()) {
            log.info("[LUXE EMAIL] Chưa cấu hình spring.mail.username hoặc đang chạy TEST, mô phỏng gửi email đơn {} thành công", orderCode);
            return false;
        }
        if (isInternalTestEmail(recipientEmail)) {
            log.info("[LUXE EMAIL] Bỏ qua gửi SMTP thực tế cho domain test nội bộ: {}", recipientEmail);
            return true;
        }

        String subject = "[LUXE Fashion] Đơn hàng #" + orderCode + " đã được giao thành công!";
        String htmlContent = templateBuilder.buildOrderCompletedHtml(order, orderCode);
        sendHtmlAsync(recipientEmail, subject, htmlContent, "giao hàng thành công đơn " + orderCode);
        return true;
    }

    @Override
    public boolean sendContactConfirmationEmail(ContactMessage contact) {
        if (contact == null || contact.getEmail() == null || contact.getEmail().isBlank()) {
            return false;
        }
        String toEmail = contact.getEmail().trim();
        log.info("[LUXE CONTACT] Đã tiếp nhận liên hệ #{} từ {} ({}) - Chủ đề: {}",
                contact.getId(), contact.getFullName(), toEmail, contact.getSubject());

        if (!isSmtpConfigured()) {
            log.info("[LUXE EMAIL] Chưa cấu hình SMTP, bỏ qua gửi email xác nhận liên hệ tới {}", toEmail);
            return false;
        }
        if (isInternalTestEmail(toEmail)) {
            log.info("[LUXE EMAIL] Bỏ qua gửi SMTP thực tế cho domain test nội bộ: {}", toEmail);
            return true;
        }

        String subject = "[LUXE Fashion] Đã tiếp nhận yêu cầu hỗ trợ: " + contact.getSubject();
        String htmlContent = templateBuilder.buildContactConfirmationHtml(contact);
        sendHtmlAsync(toEmail, subject, htmlContent, "xác nhận liên hệ #" + contact.getId());
        return true;
    }

    @Override
    public boolean sendContactReplyEmail(ContactMessage contact) {
        if (contact == null || contact.getEmail() == null || contact.getEmail().isBlank()) {
            return false;
        }
        String toEmail = contact.getEmail().trim();
        log.info("[LUXE CONTACT] Gửi phản hồi liên hệ #{} tới {}", contact.getId(), toEmail);

        if (!isSmtpConfigured()) {
            log.info("[LUXE EMAIL] Chưa cấu hình SMTP, bỏ qua gửi email phản hồi liên hệ tới {}", toEmail);
            return false;
        }
        if (isInternalTestEmail(toEmail)) {
            log.info("[LUXE EMAIL] Bỏ qua gửi SMTP thực tế cho domain test nội bộ: {}", toEmail);
            return true;
        }

        String subject = "[LUXE Fashion] Phản hồi yêu cầu hỗ trợ: " + contact.getSubject();
        String htmlContent = templateBuilder.buildContactReplyHtml(contact);
        sendHtmlAsync(toEmail, subject, htmlContent, "phản hồi liên hệ #" + contact.getId());
        return true;
    }

    private boolean isInternalTestEmail(String email) {
        if (email == null) {
            return false;
        }
        String lower = email.trim().toLowerCase(Locale.ROOT);
        return lower.endsWith("@luxe.vn") || lower.endsWith("@example.com") || lower.endsWith("@test.com");
    }

    private void sendHtmlAsync(String toEmail, String subject, String htmlContent, String logLabel) {
        CompletableFuture.runAsync(() -> {
            try {
                MimeMessage message = mailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
                helper.setFrom(new InternetAddress(fromEmail, "LUXE Fashion"));
                helper.setTo(toEmail);
                helper.setSubject(subject);
                helper.setText(htmlContent, true);
                mailSender.send(message);
                log.info("[LUXE EMAIL] Đã gửi email {} thành công tới: {}", logLabel, toEmail);
            } catch (Exception e) {
                log.error("[LUXE EMAIL] Lỗi gửi email {} tới {}: {}", logLabel, toEmail, e.getMessage());
            }
        }, mailExecutor);
    }
}

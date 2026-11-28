package com.fashionshop.be.service;

import com.fashionshop.be.domain.entity.ContactMessage;
import com.fashionshop.be.domain.entity.Order;

/**
 * Dependency Inversion Port (SOLID DIP & ISP):
 * Abstracts outbound transactional email notifications so application services
 * (AuthService, ContactService) never depend on concrete JavaMail / SMTP transport details.
 */
public interface EmailSender {

    boolean sendOtpEmail(String toEmail, String otpCode, String actionTitle, String actionDesc);

    boolean sendOrderCompletedEmail(Order order);

    boolean sendContactConfirmationEmail(ContactMessage contact);

    boolean sendContactReplyEmail(ContactMessage contact);
}

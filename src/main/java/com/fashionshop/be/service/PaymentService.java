package com.fashionshop.be.service;

import com.fashionshop.be.domain.entity.Order;
import com.fashionshop.be.domain.enums.OrderStatus;
import com.fashionshop.be.event.OrderStatusChangedEvent;
import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
import com.fashionshop.be.exception.ResourceNotFoundException;
import com.fashionshop.be.pattern.payment.VnPaySignatureVerifier;
import com.fashionshop.be.repository.OrderRepository;
import com.fashionshop.be.security.SecurityUtils;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

/**
 * Single Responsibility Application Service (SRP & DIP):
 * Coordinates online payment verification, order state transitions, and Observer event publishing,
 * while delegating HMAC signature verification through the VnPaySignatureVerifier port.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final VnPaySignatureVerifier vnPaySignatureVerifier;
    private final OrderRepository orderRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final SecurityUtils securityUtils;

    @Data
    @Builder
    public static class VnPayCallbackResult {
        private boolean success;
        private String orderCode;
        private Long orderId;
        private BigDecimal amount;
        private String bankCode;
        private String transactionNo;
        private String responseCode;
        private String message;
        private String payDate;
    }

    @Transactional
    public VnPayCallbackResult verifyVnPayCallback(Map<String, String> queryParams) {
        vnPaySignatureVerifier.verifyCallbackSignature(queryParams);

        String orderCode = queryParams.get("vnp_TxnRef");
        String responseCode = queryParams.get("vnp_ResponseCode");
        String transactionNo = queryParams.get("vnp_TransactionNo");
        String bankCode = queryParams.get("vnp_BankCode");
        String payDate = queryParams.get("vnp_PayDate");
        String amountStr = queryParams.get("vnp_Amount");

        BigDecimal paidAmount = parseVnPayAmount(amountStr);

        Order order = orderRepository.findByOrderCodeIgnoreCase(orderCode)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.ORDER_NOT_FOUND));

        boolean isSuccess = "00".equals(responseCode);

        if (isSuccess) {
            order = confirmPaymentAndPublishIfTransitioned(order, paidAmount);
            log.info("VNPay payment successful for order {}. Amount={}", orderCode, paidAmount);
        } else {
            log.warn("VNPay payment failed or cancelled for order {}. ResponseCode={}", orderCode, responseCode);
        }

        return VnPayCallbackResult.builder()
                .success(isSuccess)
                .orderCode(orderCode)
                .orderId(order.getId())
                .amount(paidAmount != null && paidAmount.compareTo(BigDecimal.ZERO) > 0 ? paidAmount : order.getTotalAmount())
                .bankCode(bankCode)
                .transactionNo(transactionNo)
                .responseCode(responseCode)
                .payDate(payDate)
                .message(isSuccess ? "Giao dịch thành công" : "Giao dịch không thành công hoặc đã bị hủy (Mã lỗi: " + responseCode + ")")
                .build();
    }

    /**
     * In-app VNPay sandbox simulation endpoint handler.
     * Guarded by order ownership/phone verification and domain payment state checks.
     */
    @Transactional
    public VnPayCallbackResult markDirectPaymentSuccess(String orderCode, String bankCode, String phone) {
        if (orderCode == null || orderCode.isBlank()) {
            throw new BusinessException(ErrorCode.ORDER_CODE_EMPTY);
        }
        Order order = orderRepository.findByOrderCodeIgnoreCase(orderCode)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.ORDER_NOT_FOUND));

        order.ensurePayableBy(securityUtils.getCurrentUserOptional().orElse(null), phone);
        Order saved = confirmPaymentAndPublishIfTransitioned(order, order.getTotalAmount());

        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
        String nowStr = ZonedDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).format(formatter);
        String txnNo = "VNP" + System.currentTimeMillis();

        log.info("Direct in-app payment successful for order {}. Amount={}", orderCode, saved.getTotalAmount());

        return VnPayCallbackResult.builder()
                .success(true)
                .orderCode(saved.getOrderCode())
                .orderId(saved.getId())
                .amount(saved.getTotalAmount())
                .bankCode(bankCode != null && !bankCode.isBlank() ? bankCode : "NCB")
                .transactionNo(txnNo)
                .responseCode("00")
                .payDate(nowStr)
                .message("Thanh toán thành công trực tiếp qua cổng VNPay trong ứng dụng LUXE")
                .build();
    }

    private BigDecimal parseVnPayAmount(String amountStr) {
        if (amountStr == null || amountStr.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(amountStr.trim()).divide(BigDecimal.valueOf(100));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private Order confirmPaymentAndPublishIfTransitioned(Order order, BigDecimal paidAmount) {
        OrderStatus previousStatus = order.getStatus();
        order.confirmOnlinePayment(paidAmount);
        Order saved = orderRepository.save(order);
        if (previousStatus != saved.getStatus()) {
            try {
                eventPublisher.publishEvent(new OrderStatusChangedEvent(saved, saved.getStatus()));
            } catch (Exception ignored) {
                // Keep online payment confirmation resilient if a downstream observer fails
            }
        }
        return saved;
    }
}

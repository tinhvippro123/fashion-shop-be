package com.fashionshop.be.pattern.payment;

import com.fashionshop.be.config.VnPayConfig;
import com.fashionshop.be.domain.entity.Order;
import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * GoF Adapter Pattern & Single Responsibility (SRP / DIP / ISP):
 * Adapts external VNPay query-signing and HMAC-SHA512 verification protocol
 * behind the segregated VnPayUrlGenerator and VnPaySignatureVerifier ports, keeping PaymentService free of gateway wire details.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class VnPayGatewayAdapter implements VnPayUrlGenerator, VnPaySignatureVerifier {

    private static final ZoneId VNPAY_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter VNPAY_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final VnPayConfig vnPayConfig;

    @Override
    public String createVnPayPaymentUrl(Order order, String ipAddress) {
        if (order == null || order.getTotalAmount() == null) {
            throw new BusinessException(ErrorCode.PAYMENT_INVALID);
        }

        long amount = order.getTotalAmount().longValue() * 100L;
        ZonedDateTime now = ZonedDateTime.now(VNPAY_ZONE);
        String vnpCreateDate = now.format(VNPAY_TIME_FORMAT);
        String vnpExpireDate = now.plusMinutes(15).format(VNPAY_TIME_FORMAT);

        Map<String, String> vnpParams = new HashMap<>();
        vnpParams.put("vnp_Version", "2.1.0");
        vnpParams.put("vnp_Command", "pay");
        vnpParams.put("vnp_TmnCode", vnPayConfig.getVnpTmnCode());
        vnpParams.put("vnp_Amount", String.valueOf(amount));
        vnpParams.put("vnp_CurrCode", "VND");
        vnpParams.put("vnp_TxnRef", order.getOrderCode());
        vnpParams.put("vnp_OrderInfo", "Thanh toan don hang " + order.getOrderCode());
        vnpParams.put("vnp_OrderType", "other");
        vnpParams.put("vnp_Locale", "vn");
        vnpParams.put("vnp_ReturnUrl", vnPayConfig.getVnpReturnUrl());
        vnpParams.put("vnp_IpAddr", (ipAddress == null || ipAddress.isBlank()) ? "127.0.0.1" : ipAddress);
        vnpParams.put("vnp_CreateDate", vnpCreateDate);
        vnpParams.put("vnp_ExpireDate", vnpExpireDate);

        List<String> fieldNames = new ArrayList<>(vnpParams.keySet());
        Collections.sort(fieldNames);

        StringBuilder hashData = new StringBuilder();
        StringBuilder query = new StringBuilder();

        boolean first = true;
        for (String fieldName : fieldNames) {
            String fieldValue = vnpParams.get(fieldName);
            if (fieldValue != null && !fieldValue.isEmpty()) {
                if (!first) {
                    hashData.append('&');
                    query.append('&');
                }
                String encodedValue = URLEncoder.encode(fieldValue, StandardCharsets.US_ASCII);
                hashData.append(fieldName).append('=').append(encodedValue);
                query.append(URLEncoder.encode(fieldName, StandardCharsets.US_ASCII))
                        .append('=')
                        .append(encodedValue);
                first = false;
            }
        }

        String vnpSecureHash = vnPayConfig.hmacSHA512(vnPayConfig.getVnpHashSecret(), hashData.toString());
        query.append("&vnp_SecureHash=").append(vnpSecureHash);

        return vnPayConfig.getVnpPayUrl() + "?" + query;
    }

    @Override
    public void verifyCallbackSignature(Map<String, String> queryParams) {
        String secureHash = queryParams == null ? null : queryParams.get("vnp_SecureHash");
        if (secureHash == null || secureHash.isBlank()) {
            throw new BusinessException(ErrorCode.VNPAY_SIGNATURE_MISSING);
        }

        Map<String, String> fields = new HashMap<>();
        for (Map.Entry<String, String> entry : queryParams.entrySet()) {
            if (entry.getKey() != null && !entry.getKey().isBlank()
                    && !entry.getKey().equals("vnp_SecureHash")
                    && !entry.getKey().equals("vnp_SecureHashType")) {
                fields.put(entry.getKey(), entry.getValue());
            }
        }

        String calculatedHash = vnPayConfig.hashAllFields(fields);
        if (!calculatedHash.equalsIgnoreCase(secureHash)) {
            log.error("VNPay Hash mismatch! calculated={}, received={}", calculatedHash, secureHash);
            throw new BusinessException(ErrorCode.VNPAY_SIGNATURE_INVALID);
        }
    }
}

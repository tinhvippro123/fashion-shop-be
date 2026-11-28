package com.fashionshop.be.controller;

import com.fashionshop.be.dto.OrderDtos;
import com.fashionshop.be.dto.response.ApiResponse;
import com.fashionshop.be.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/payment")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @GetMapping("/vnpay/callback")
    public ApiResponse<OrderDtos.VnPayCallbackResult> handleVnPayCallback(@RequestParam Map<String, String> queryParams) {
        OrderDtos.VnPayCallbackResult result = paymentService.verifyVnPayCallback(queryParams);
        return ApiResponse.ok("Xử lý kết quả giao dịch VNPay thành công", result);
    }

    @PostMapping("/direct-pay")
    public ApiResponse<OrderDtos.VnPayCallbackResult> handleDirectPay(
            @Valid @RequestBody(required = false) OrderDtos.DirectPayRequest body
    ) {
        String orderCode = body == null ? null : body.getOrderCode();
        String bankCode = (body == null || body.getBankCode() == null) ? "NCB" : body.getBankCode();
        String phone = body == null ? null : body.getPhone();
        OrderDtos.VnPayCallbackResult result = paymentService.markDirectPaymentSuccess(orderCode, bankCode, phone);
        return ApiResponse.ok("Thanh toán thành công trực tiếp", result);
    }
}

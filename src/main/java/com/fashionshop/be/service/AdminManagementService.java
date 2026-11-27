package com.fashionshop.be.service;

import com.fashionshop.be.dto.AdminDtos;
import com.fashionshop.be.dto.CatalogDtos;
import com.fashionshop.be.dto.OrderDtos;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Thin Facade Service:
 * Preserves backwards compatibility while delegating Voucher, Customer, and Review operations
 * to dedicated Single-Responsibility services.
 */
@Service
@RequiredArgsConstructor
public class AdminManagementService {

    private final AdminVoucherService adminVoucherService;
    private final AdminCustomerService adminCustomerService;
    private final ReviewService reviewService;

    @Transactional(readOnly = true)
    public List<OrderDtos.VoucherDto> getAllVouchers() {
        return adminVoucherService.getAllVouchers();
    }

    @Transactional
    public OrderDtos.VoucherDto createVoucher(OrderDtos.VoucherUpsertRequest request) {
        return adminVoucherService.createVoucher(request);
    }

    @Transactional
    public OrderDtos.VoucherDto updateVoucher(Long id, OrderDtos.VoucherUpsertRequest request) {
        return adminVoucherService.updateVoucher(id, request);
    }

    @Transactional
    public OrderDtos.VoucherDto changeVoucherAction(Long id, String action) {
        return adminVoucherService.changeVoucherAction(id, action);
    }

    @Transactional(readOnly = true)
    public List<AdminDtos.CustomerDto> getAllCustomers() {
        return adminCustomerService.getAllCustomers();
    }

    @Transactional(readOnly = true)
    public AdminDtos.CustomerDto getCustomerDetail(Long id) {
        return adminCustomerService.getCustomerDetail(id);
    }

    @Transactional
    public AdminDtos.CustomerDto toggleCustomerStatus(Long id, String status) {
        return adminCustomerService.toggleCustomerStatus(id, status);
    }

    @Transactional(readOnly = true)
    public List<CatalogDtos.ReviewDto> getAllReviews() {
        return reviewService.getAllReviews();
    }

    @Transactional
    public CatalogDtos.ReviewDto replyReview(Long id, String reply) {
        return reviewService.replyReview(id, reply);
    }

    @Transactional
    public CatalogDtos.ReviewDto toggleReviewVisibility(Long id) {
        return reviewService.toggleReviewVisibility(id);
    }

    @Transactional
    public void deleteReview(Long id) {
        reviewService.deleteReview(id);
    }
}

package com.fashionshop.be.service;

import com.fashionshop.be.domain.entity.Product;
import com.fashionshop.be.domain.entity.Review;
import com.fashionshop.be.domain.entity.User;
import com.fashionshop.be.domain.enums.OrderStatus;
import com.fashionshop.be.dto.CatalogDtos;
import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
import com.fashionshop.be.exception.ResourceNotFoundException;
import com.fashionshop.be.mapper.CatalogMapper;
import com.fashionshop.be.repository.OrderItemRepository;
import com.fashionshop.be.repository.ProductRepository;
import com.fashionshop.be.repository.ReviewRepository;
import com.fashionshop.be.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Single Responsibility Service:
 * Manages both customer product reviews (verified-purchase eligibility) and admin review moderation.
 */
@Service
@RequiredArgsConstructor
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final ProductRepository productRepository;
    private final OrderItemRepository orderItemRepository;
    private final SecurityUtils securityUtils;
    private final CatalogMapper catalogMapper;

    @Transactional(readOnly = true)
    public List<CatalogDtos.ReviewDto> getProductReviews(Long productId) {
        return reviewRepository.findByProductIdAndIsVisibleTrueOrderByCreatedAtDesc(productId)
                .stream()
                .map(catalogMapper::toReviewDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public CatalogDtos.ReviewEligibilityDto getReviewEligibility(Long productId) {
        Optional<User> userOpt = securityUtils.getCurrentUserOptional();
        if (userOpt.isEmpty()) {
            return CatalogDtos.ReviewEligibilityDto.builder()
                    .canReview(false)
                    .purchased(false)
                    .reviewed(false)
                    .reason("NOT_LOGGED_IN")
                    .build();
        }
        User user = userOpt.get();
        boolean reviewed = reviewRepository.existsByUserIdAndProductId(user.getId(), productId);
        if (reviewed) {
            return CatalogDtos.ReviewEligibilityDto.builder()
                    .canReview(false)
                    .purchased(true)
                    .reviewed(true)
                    .reason("ALREADY_REVIEWED")
                    .build();
        }

        boolean purchased = orderItemRepository.hasUserPurchasedProduct(user.getId(), productId, OrderStatus.COMPLETED);
        if (!purchased) {
            return CatalogDtos.ReviewEligibilityDto.builder()
                    .canReview(false)
                    .purchased(false)
                    .reviewed(false)
                    .reason("NOT_PURCHASED")
                    .build();
        }

        return CatalogDtos.ReviewEligibilityDto.builder()
                .canReview(true)
                .purchased(true)
                .reviewed(false)
                .reason(null)
                .build();
    }

    @Transactional
    public CatalogDtos.ReviewDto addProductReview(Long productId, CatalogDtos.CreateReviewRequest request) {
        User user = securityUtils.getCurrentUserRequired();
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.PRODUCT_NOT_FOUND));

        boolean purchased = orderItemRepository.hasUserPurchasedProduct(user.getId(), productId, OrderStatus.COMPLETED);
        if (!purchased) {
            throw new BusinessException(ErrorCode.REVIEW_PURCHASE_REQUIRED);
        }

        boolean reviewed = reviewRepository.existsByUserIdAndProductId(user.getId(), productId);
        if (reviewed) {
            throw new BusinessException(ErrorCode.REVIEW_ALREADY_EXISTS);
        }

        Review review = Review.builder()
                .user(user)
                .product(product)
                .rating(request.getRating())
                .comment(request.getComment().trim())
                .isVisible(true)
                .build();

        return catalogMapper.toReviewDto(reviewRepository.save(review));
    }

    // ================== ADMIN REVIEW MODERATION ==================

    @Transactional(readOnly = true)
    public List<CatalogDtos.ReviewDto> getAllReviews() {
        return reviewRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(catalogMapper::toReviewDto)
                .toList();
    }

    @Transactional
    public CatalogDtos.ReviewDto replyReview(Long id, String reply) {
        Review review = reviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.REVIEW_NOT_FOUND));
        review.reply(reply);
        return catalogMapper.toReviewDto(reviewRepository.save(review));
    }

    @Transactional
    public CatalogDtos.ReviewDto toggleReviewVisibility(Long id) {
        Review review = reviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.REVIEW_NOT_FOUND));
        review.toggleVisibility();
        return catalogMapper.toReviewDto(reviewRepository.save(review));
    }

    @Transactional
    public void deleteReview(Long id) {
        Review review = reviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.REVIEW_NOT_FOUND));
        reviewRepository.delete(review);
    }
}

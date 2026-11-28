package com.fashionshop.be;

import com.fashionshop.be.domain.entity.Order;
import com.fashionshop.be.domain.entity.User;
import com.fashionshop.be.domain.enums.OrderStatus;
import com.fashionshop.be.domain.enums.PaymentMethod;
import com.fashionshop.be.domain.enums.PaymentStatus;
import com.fashionshop.be.domain.enums.Role;
import com.fashionshop.be.dto.AdminDtos;
import com.fashionshop.be.dto.CatalogDtos;
import com.fashionshop.be.repository.OrderRepository;
import com.fashionshop.be.repository.ProductRepository;
import com.fashionshop.be.repository.UserRepository;
import com.fashionshop.be.service.AccountService;
import com.fashionshop.be.service.AdminCustomerService;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class NPlusOneQueryOptimizationTest {

    @Autowired
    private AdminCustomerService adminCustomerService;

    @Autowired
    private AccountService accountService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void adminGetAllCustomersShouldBatchAggregateOrderStatsWithoutNPlusOneQueries() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        User goldBuyer = userRepository.save(User.builder()
                .email("gold-" + suffix + "@luxe.vn")
                .passwordHash("hashed")
                .fullName("Khách Vàng Batch")
                .phone("0901112222")
                .role(Role.CUSTOMER)
                .build());

        orderRepository.save(Order.builder()
                .orderCode("ORD-GOLD-OK-" + suffix)
                .user(goldBuyer)
                .recipientName("Khách Vàng Batch")
                .recipientPhone("0901112222")
                .shippingAddress("123 Lê Lợi, Q.1, TP.HCM")
                .paymentMethod(PaymentMethod.COD)
                .paymentStatus(PaymentStatus.PAID)
                .status(OrderStatus.COMPLETED)
                .subtotal(new BigDecimal("2500000"))
                .totalAmount(new BigDecimal("2500000"))
                .build());

        orderRepository.save(Order.builder()
                .orderCode("ORD-GOLD-CAN-" + suffix)
                .user(goldBuyer)
                .recipientName("Khách Vàng Batch")
                .recipientPhone("0901112222")
                .shippingAddress("123 Lê Lợi, Q.1, TP.HCM")
                .paymentMethod(PaymentMethod.COD)
                .paymentStatus(PaymentStatus.UNPAID)
                .status(OrderStatus.CANCELLED)
                .subtotal(new BigDecimal("900000"))
                .totalAmount(new BigDecimal("900000"))
                .build());

        for (int i = 1; i <= 8; i++) {
            userRepository.save(User.builder()
                    .email("member-" + i + "-" + suffix + "@luxe.vn")
                    .passwordHash("hashed")
                    .fullName("Khách Thứ " + i)
                    .role(Role.CUSTOMER)
                    .build());
        }

        Statistics stats = enableAndResetHibernateStats();

        List<AdminDtos.CustomerDto> customers = adminCustomerService.getAllCustomers();

        long executedStatements = stats.getPrepareStatementCount();
        assertTrue(customers.size() >= 9);

        AdminDtos.CustomerDto goldDto = customers.stream()
                .filter(c -> goldBuyer.getEmail().equals(c.getEmail()))
                .findFirst()
                .orElseThrow();
        assertEquals(2, goldDto.getTotalOrders(), "Total orders must include all orders placed by customer");
        assertEquals(0, new BigDecimal("2500000").compareTo(goldDto.getTotalSpentRaw()),
                "Total spent must exclude CANCELLED orders");
        assertEquals("Vàng", goldDto.getTier());

        assertTrue(executedStatements <= 3,
                "Expected at most 3 SQL statements for getAllCustomers(), but executed " + executedStatements + " (N+1 detected)");
    }

    @Test
    void getMyWishlistShouldBatchLoadProductsAndStatsWithoutPerProductQueries() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String email = "wishlist-" + suffix + "@luxe.vn";
        userRepository.save(User.builder()
                .email(email)
                .passwordHash("hashed")
                .fullName("Khách Yêu Thích")
                .role(Role.CUSTOMER)
                .build());

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        email, null, List.of(new SimpleGrantedAuthority("ROLE_CUSTOMER"))
                )
        );

        List<Long> productIds = productRepository.findByIsActiveTrueOrderByCreatedAtDesc()
                .stream()
                .limit(8)
                .map(p -> p.getId())
                .toList();
        assertTrue(productIds.size() >= 6, "Expected at least 6 active seeded products");

        for (Long productId : productIds) {
            accountService.toggleWishlist(productId);
        }

        Statistics stats = enableAndResetHibernateStats();

        List<CatalogDtos.ProductResponseDto> wishlist = accountService.getMyWishlist();

        long executedStatements = stats.getPrepareStatementCount();
        assertEquals(productIds.size(), wishlist.size());
        assertNull(wishlist.get(0).getProductColors().get(0).getVariants().get(0).getCostPrice(),
                "Customer wishlist DTO must still hide internal variant costPrice");

        assertTrue(executedStatements <= 10,
                "Expected bounded batch SQL statements (<= 10) for getMyWishlist() with "
                        + productIds.size() + " items, but executed " + executedStatements + " (N+1 detected)");
    }

    private Statistics enableAndResetHibernateStats() {
        SessionFactory sessionFactory = entityManagerFactory.unwrap(SessionFactory.class);
        Statistics stats = sessionFactory.getStatistics();
        stats.setStatisticsEnabled(true);
        stats.clear();
        return stats;
    }
}

package com.fashionshop.be;

import com.fashionshop.be.domain.entity.Order;
import com.fashionshop.be.domain.entity.User;
import com.fashionshop.be.domain.entity.UserAddress;
import com.fashionshop.be.domain.enums.OrderStatus;
import com.fashionshop.be.domain.enums.PaymentMethod;
import com.fashionshop.be.domain.enums.PaymentStatus;
import com.fashionshop.be.domain.enums.Role;
import com.fashionshop.be.domain.enums.UserStatus;
import com.fashionshop.be.dto.AuthDtos;
import com.fashionshop.be.repository.OrderRepository;
import com.fashionshop.be.repository.UserAddressRepository;
import com.fashionshop.be.repository.UserRepository;
import com.fashionshop.be.service.AccountService;
import com.fashionshop.be.service.AddressUtils;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
public class AddressSyncTest {

    @Autowired
    private AccountService accountService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private UserAddressRepository userAddressRepository;

    @Test
    void testAddressParsing() {
        AddressUtils.ParsedAddress p4 = AddressUtils.parseAddress("Số 123 Lê Lợi, Phường Bến Nghé, Quận 1, Thành phố Hồ Chí Minh");
        assertEquals("Thành phố Hồ Chí Minh", p4.getProvince());
        assertEquals("Quận 1", p4.getDistrict());
        assertEquals("Phường Bến Nghé", p4.getWard());
        assertEquals("Số 123 Lê Lợi", p4.getStreetAddress());

        AddressUtils.ParsedAddress p3 = AddressUtils.parseAddress("Phường 5, Quận 3, TP Hồ Chí Minh");
        assertEquals("TP Hồ Chí Minh", p3.getProvince());
        assertEquals("Quận 3", p3.getDistrict());
        assertEquals("", p3.getWard());
        assertEquals("Phường 5", p3.getStreetAddress());

        assertEquals("so 123 le loi", AddressUtils.normalize("Số 123,  Lê Lợi -"));
    }

    @Test
    void testAutoPopulateAddressFromOrdersWhenAddressBookEmpty() {
        User user = userRepository.save(User.builder()
                .email("test_order_sync@luxe.vn")
                .passwordHash("hash")
                .fullName("Phạm Sơn Tây")
                .phone("0912345678")
                .role(Role.CUSTOMER)
                .status(UserStatus.ACTIVE)
                .build());

        Order order = Order.builder()
                .orderCode("ORD-SYNC-TEST-001")
                .user(user)
                .recipientName("Phạm Sơn Tây")
                .recipientPhone("0912345678")
                .shippingAddress("128 Trần Phú, Phường 4, Quận 5, TP. Hồ Chí Minh")
                .paymentMethod(PaymentMethod.COD)
                .paymentStatus(PaymentStatus.PAID)
                .status(OrderStatus.COMPLETED)
                .subtotal(new BigDecimal("500000"))
                .totalAmount(new BigDecimal("530000"))
                .build();
        orderRepository.save(order);

        // Giả lập đăng nhập user
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user.getEmail(), null,
                        List.of(new SimpleGrantedAuthority("ROLE_CUSTOMER")))
        );

        // Ban đầu sổ địa chỉ chưa có gì
        List<UserAddress> before = userAddressRepository.findByUserIdOrderByIsDefaultDescIdDesc(user.getId());
        assertTrue(before.isEmpty());

        // Khi gọi getMyAddresses(), hệ thống tự động kiểm tra đơn hàng và điền vào sổ địa chỉ
        List<AuthDtos.AddressDto> result = accountService.getMyAddresses();
        assertFalse(result.isEmpty());
        assertEquals(1, result.size());
        AuthDtos.AddressDto addrDto = result.get(0);
        assertTrue(addrDto.isDefault());
        assertEquals("128 Trần Phú, Phường 4, Quận 5, TP. Hồ Chí Minh", addrDto.getFullAddress());
        assertEquals("Phạm Sơn Tây", addrDto.getRecipientName());
        assertEquals("0912345678", addrDto.getPhone());

        // Kiểm tra trong database đã được lưu lại
        List<UserAddress> after = userAddressRepository.findByUserIdOrderByIsDefaultDescIdDesc(user.getId());
        assertEquals(1, after.size());
        assertTrue(after.get(0).isDefault());
        assertEquals("128 Trần Phú, Phường 4, Quận 5, TP. Hồ Chí Minh", after.get(0).getFullAddress());
    }

    @Test
    void testAddressCrudThroughUserAggregateMaintainsSingleDefaultInvariant() {
        User user = userRepository.save(User.builder()
                .email("aggregate_addr_test@luxe.vn")
                .passwordHash("hash")
                .fullName("Lê Thanh Tùng")
                .role(Role.CUSTOMER)
                .status(UserStatus.ACTIVE)
                .build());

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user.getEmail(), null,
                        List.of(new SimpleGrantedAuthority("ROLE_CUSTOMER")))
        );

        AuthDtos.AddressDto first = accountService.addAddress(new AuthDtos.AddressUpsertRequest(
                "Lê Thanh Tùng",
                "0911222333",
                "TP. Hồ Chí Minh",
                "Quận 1",
                "Phường Bến Nghé",
                "10 Đồng Khởi",
                null,
                false
        ));
        assertTrue(first.isDefault(), "First address must automatically become default");

        AuthDtos.AddressDto second = accountService.addAddress(new AuthDtos.AddressUpsertRequest(
                "Lê Thanh Tùng Cơ quan",
                "0911222333",
                "TP. Hồ Chí Minh",
                "Quận 3",
                "Phường Võ Thị Sáu",
                "200 Pasteur",
                null,
                true
        ));
        assertTrue(second.isDefault());

        List<AuthDtos.AddressDto> afterAdd = accountService.getMyAddresses();
        assertEquals(2, afterAdd.size());
        assertEquals(1, afterAdd.stream().filter(AuthDtos.AddressDto::isDefault).count());

        // Unchecking default on second must promote first back to default
        AuthDtos.AddressDto updatedSecond = accountService.updateAddress(second.getId(), new AuthDtos.AddressUpsertRequest(
                "Lê Thanh Tùng Chi nhánh",
                "0911222333",
                "TP. Hồ Chí Minh",
                "Quận 3",
                "Phường Võ Thị Sáu",
                "202 Pasteur",
                null,
                false
        ));
        assertFalse(updatedSecond.isDefault());

        // Deleting default address (first) must promote remaining address (second) to default
        accountService.deleteAddress(first.getId());
        List<AuthDtos.AddressDto> remaining = accountService.getMyAddresses();
        assertEquals(1, remaining.size());
        assertTrue(remaining.get(0).isDefault());
        assertEquals(second.getId(), remaining.get(0).getId());

        SecurityContextHolder.clearContext();
    }
}

package com.fashionshop.be.service;

import com.fashionshop.be.domain.enums.OrderStatus;

import java.util.EnumMap;

public final class OrderNotificationTemplates {

    private record Template(String title, String messageFormat) {
    }

    private static final EnumMap<OrderStatus, Template> TEMPLATES = new EnumMap<>(OrderStatus.class);

    static {
        TEMPLATES.put(OrderStatus.PENDING, new Template(
                "Cập nhật đơn hàng %s",
                "Đơn hàng %s đã được cập nhật trạng thái mới."
        ));
        TEMPLATES.put(OrderStatus.PROCESSING, new Template(
                "Đơn hàng đang chuẩn bị",
                "Đơn hàng %s đã được xác nhận và đang được chuẩn bị đóng gói."
        ));
        TEMPLATES.put(OrderStatus.SHIPPING, new Template(
                "Đơn hàng đang được giao",
                "Đơn hàng %s đã được gửi tới đơn vị vận chuyển và đang trên đường giao đến bạn."
        ));
        TEMPLATES.put(OrderStatus.COMPLETED, new Template(
                "Đơn hàng đã giao thành công",
                "Đơn hàng %s đã được giao hoàn tất. Cảm ơn bạn đã lựa chọn mua sắm tại LUXE Fashion!"
        ));
        TEMPLATES.put(OrderStatus.CANCELLED, new Template(
                "Đơn hàng đã hủy",
                "Đơn hàng %s đã được hủy cập nhật."
        ));
    }

    private OrderNotificationTemplates() {
    }

    public static String title(OrderStatus status, String orderCode) {
        OrderStatus effective = status != null ? status : OrderStatus.PENDING;
        Template template = TEMPLATES.get(effective);
        return effective == OrderStatus.PENDING
                ? String.format(template.title(), orderCode)
                : template.title();
    }

    public static String message(OrderStatus status, String orderCode) {
        OrderStatus effective = status != null ? status : OrderStatus.PENDING;
        return String.format(TEMPLATES.get(effective).messageFormat(), orderCode);
    }
}

package com.fashionshop.be.service;

import com.fashionshop.be.domain.entity.ContactMessage;
import com.fashionshop.be.domain.entity.Order;
import com.fashionshop.be.domain.entity.OrderItem;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * Single Responsibility Component (SOLID SRP):
 * Dedicated exclusively to rendering safe, escaped HTML email templates for OTP, Order, and Contact flows,
 * completely decoupled from SMTP transport, thread pools, and Repositories.
 */
@Component
public class EmailTemplateBuilder {

    public String buildOtpHtml(String toEmail, String otpCode, String actionTitle, String actionDesc) {
        return "<!DOCTYPE html>"
                + "<html lang='vi'>"
                + "<head><meta charset='UTF-8'></head>"
                + "<body style='margin:0;padding:0;background-color:#f4f5f7;font-family:Arial,Helvetica,sans-serif;color:#333;'>"
                + "  <table width='100%' cellpadding='0' cellspacing='0' style='background-color:#f4f5f7;padding:30px 15px;'>"
                + "    <tr><td align='center'>"
                + "      <table width='100%' max-width='560px' cellpadding='0' cellspacing='0' style='max-width:560px;background:#ffffff;border-radius:12px;overflow:hidden;box-shadow:0 4px 15px rgba(0,0,0,0.06);'>"
                + "        <tr><td style='background:#111111;padding:24px 30px;text-align:center;'>"
                + "          <h1 style='margin:0;font-size:24px;letter-spacing:4px;color:#ffffff;font-weight:700;'>LUXE FASHION</h1>"
                + "          <p style='margin:4px 0 0;font-size:11px;color:#c5a880;letter-spacing:2px;text-transform:uppercase;'>Đẳng Cấp Thời Trang Hiện Đại</p>"
                + "        </td></tr>"
                + "        <tr><td style='padding:35px 30px;'>"
                + "          <h2 style='margin:0 0 16px;font-size:20px;color:#111111;font-weight:700;'>" + escapeHtml(actionTitle) + "</h2>"
                + "          <p style='margin:0 0 20px;font-size:14px;line-height:22px;color:#555555;'>"
                + "            Xin chào <strong>" + escapeHtml(toEmail) + "</strong>,<br/>"
                +              escapeHtml(actionDesc) + ". Vui lòng sử dụng mã xác thực OTP bên dưới để tiếp tục:"
                + "          </p>"
                + "          <div style='background:#faf7f2;border:1px dashed #d6b285;border-radius:8px;padding:20px;text-align:center;margin:25px 0;'>"
                + "            <span style='font-size:12px;color:#8c6d3e;text-transform:uppercase;letter-spacing:1.5px;font-weight:600;'>MÃ XÁC THỰC CỦA BẠN</span>"
                + "            <div style='font-size:34px;font-weight:800;letter-spacing:8px;color:#111111;margin-top:8px;font-family:monospace;'>" + escapeHtml(otpCode) + "</div>"
                + "          </div>"
                + "          <p style='margin:0 0 10px;font-size:13px;color:#777777;line-height:20px;'>"
                + "            ⏱️ Mã xác thực này có hiệu lực trong vòng <strong>5 phút</strong>.<br/>"
                + "            🔒 Để bảo đảm an toàn, vui lòng không chia sẻ mã này cho bất kỳ ai khác."
                + "          </p>"
                + "        </td></tr>"
                + "        <tr><td style='background:#fafafa;padding:20px 30px;border-top:1px solid #eeeeee;text-align:center;font-size:12px;color:#999999;'>"
                + "          <p style='margin:0 0 4px;'>Nếu bạn không thực hiện yêu cầu này, vui lòng bỏ qua email.</p>"
                + "          <p style='margin:0;'>© 2026 LUXE Fashion Store. Mọi quyền được bảo lưu.</p>"
                + "        </td></tr>"
                + "      </table>"
                + "    </td></tr>"
                + "  </table>"
                + "</body></html>";
    }

    public String buildOrderCompletedHtml(Order order, String orderCode) {
        String recipientName = order.getRecipientName() != null ? escapeHtml(order.getRecipientName()) : "Quý khách";
        String recipientPhone = order.getRecipientPhone() != null ? escapeHtml(order.getRecipientPhone()) : "";
        String shippingAddress = order.getShippingAddress() != null ? escapeHtml(order.getShippingAddress()) : "";
        String paymentMethod = order.getPaymentMethod() != null ? order.getPaymentMethod().getDisplayName() : "COD";
        String totalFormatted = order.getTotalAmount() != null
                ? String.format(Locale.GERMANY, "%,d đ", order.getTotalAmount().longValue())
                : "0 đ";

        StringBuilder itemsHtml = new StringBuilder();
        if (order.getItems() != null && !order.getItems().isEmpty()) {
            for (OrderItem item : order.getItems()) {
                String variantInfo = "";
                if (item.getColorName() != null || item.getSizeName() != null) {
                    variantInfo = " (" + (item.getColorName() != null ? escapeHtml(item.getColorName()) : "")
                            + (item.getSizeName() != null ? " / " + escapeHtml(item.getSizeName()) : "") + ")";
                }
                String itemPrice = item.getUnitPrice() != null
                        ? String.format(Locale.GERMANY, "%,d đ", item.getUnitPrice().longValue())
                        : "";
                itemsHtml.append("<tr>")
                        .append("<td style='padding:10px 0;border-bottom:1px solid #f0f0f0;font-size:13px;color:#333;'>")
                        .append("<strong>").append(escapeHtml(item.getProductName())).append("</strong>")
                        .append("<div style='font-size:12px;color:#777;'>").append(variantInfo).append(" x ").append(item.getQuantity()).append("</div>")
                        .append("</td>")
                        .append("<td style='padding:10px 0;border-bottom:1px solid #f0f0f0;font-size:13px;color:#111;text-align:right;font-weight:600;'>")
                        .append(itemPrice)
                        .append("</td>")
                        .append("</tr>");
            }
        }

        return "<!DOCTYPE html>"
                + "<html lang='vi'>"
                + "<head><meta charset='UTF-8'></head>"
                + "<body style='margin:0;padding:0;background-color:#f4f5f7;font-family:Arial,Helvetica,sans-serif;color:#333;'>"
                + "  <table width='100%' cellpadding='0' cellspacing='0' style='background-color:#f4f5f7;padding:30px 15px;'>"
                + "    <tr><td align='center'>"
                + "      <table width='100%' max-width='580px' cellpadding='0' cellspacing='0' style='max-width:580px;background:#ffffff;border-radius:12px;overflow:hidden;box-shadow:0 4px 15px rgba(0,0,0,0.06);'>"
                + "        <tr><td style='background:#111111;padding:24px 30px;text-align:center;'>"
                + "          <h1 style='margin:0;font-size:24px;letter-spacing:4px;color:#ffffff;font-weight:700;'>LUXE FASHION</h1>"
                + "          <p style='margin:4px 0 0;font-size:11px;color:#c5a880;letter-spacing:2px;text-transform:uppercase;'>Đẳng Cấp Thời Trang Hiện Đại</p>"
                + "        </td></tr>"
                + "        <tr><td style='padding:35px 30px;'>"
                + "          <div style='text-align:center;margin-bottom:20px;'>"
                + "            <span style='display:inline-block;background:#e8f5e9;color:#2e7d32;font-size:12px;font-weight:700;padding:6px 14px;border-radius:20px;text-transform:uppercase;letter-spacing:1px;'>✓ Giao Hàng Thành Công</span>"
                + "            <h2 style='margin:12px 0 6px;font-size:20px;color:#111111;font-weight:700;'>ĐƠN HÀNG #" + escapeHtml(orderCode) + "</h2>"
                + "          </div>"
                + "          <p style='margin:0 0 18px;font-size:14px;line-height:22px;color:#555555;'>"
                + "            Xin chào <strong>" + recipientName + "</strong>,<br/>"
                + "            LUXE Fashion xin thông báo đơn hàng của bạn đã được giao hoàn tất. Hy vọng bạn hài lòng với những sản phẩm thời trang từ LUXE!"
                + "          </p>"
                + "          <div style='background:#f9fafb;border:1px solid #e5e7eb;border-radius:8px;padding:16px;margin:20px 0;font-size:13px;line-height:20px;color:#444;'>"
                + "            <div style='font-weight:700;color:#111;margin-bottom:8px;text-transform:uppercase;font-size:11px;letter-spacing:1px;'>THÔNG TIN GIAO HÀNG</div>"
                + "            <div><strong>Người nhận:</strong> " + recipientName + " (" + recipientPhone + ")</div>"
                + "            <div><strong>Địa chỉ:</strong> " + shippingAddress + "</div>"
                + "            <div><strong>Hình thức thanh toán:</strong> " + escapeHtml(paymentMethod) + "</div>"
                + "          </div>"
                + "          <div style='margin:25px 0 15px;'>"
                + "            <div style='font-weight:700;color:#111;margin-bottom:10px;text-transform:uppercase;font-size:11px;letter-spacing:1px;'>CHI TIẾT SẢN PHẨM</div>"
                + "            <table width='100%' cellpadding='0' cellspacing='0'>"
                +                itemsHtml
                + "            </table>"
                + "          </div>"
                + "          <div style='background:#faf7f2;border-left:4px solid #c5a880;padding:12px 16px;margin:20px 0;display:flex;justify-content:space-between;'>"
                + "            <span style='font-size:14px;font-weight:700;color:#111;'>TỔNG THANH TOÁN:</span>"
                + "            <span style='font-size:16px;font-weight:800;color:#e10600;float:right;'>" + totalFormatted + "</span>"
                + "            <div style='clear:both;'></div>"
                + "          </div>"
                + "          <p style='margin:20px 0 0;font-size:13px;color:#777777;line-height:20px;'>"
                + "            📞 Nếu quý khách có bất kỳ thắc mắc hoặc cần hỗ trợ đổi trả sản phẩm, xin vui lòng liên hệ hotline <strong>1800 2026</strong> hoặc gửi phản hồi trực tiếp qua email này.<br/>"
                + "            Chân thành cảm ơn bạn đã đồng hành cùng LUXE Fashion!"
                + "          </p>"
                + "        </td></tr>"
                + "        <tr><td style='background:#fafafa;padding:20px 30px;border-top:1px solid #eeeeee;text-align:center;font-size:12px;color:#999999;'>"
                + "          <p style='margin:0 0 4px;'>Email tự động từ hệ thống LUXE Fashion Store.</p>"
                + "          <p style='margin:0;'>© 2026 LUXE Fashion Store. Mọi quyền được bảo lưu.</p>"
                + "        </td></tr>"
                + "      </table>"
                + "    </td></tr>"
                + "  </table>"
                + "</body></html>";
    }

    public String buildContactConfirmationHtml(ContactMessage contact) {
        return "<!DOCTYPE html>"
                + "<html lang='vi'><head><meta charset='UTF-8'></head>"
                + "<body style='margin:0;padding:0;background-color:#f4f5f7;font-family:Arial,Helvetica,sans-serif;color:#333;'>"
                + "  <table width='100%' cellpadding='0' cellspacing='0' style='background-color:#f4f5f7;padding:30px 15px;'>"
                + "    <tr><td align='center'>"
                + "      <table width='100%' cellpadding='0' cellspacing='0' style='max-width:560px;background:#ffffff;border-radius:10px;overflow:hidden;border:1px solid #e5e5e5;'>"
                + "        <tr><td style='background:#111111;padding:24px 30px;text-align:center;'>"
                + "          <h1 style='margin:0;font-size:22px;letter-spacing:4px;color:#ffffff;font-weight:700;'>LUXE FASHION</h1>"
                + "        </td></tr>"
                + "        <tr><td style='padding:32px 30px;'>"
                + "          <h2 style='margin:0 0 14px;font-size:18px;color:#111111;'>Chúng tôi đã tiếp nhận yêu cầu của bạn</h2>"
                + "          <p style='margin:0 0 16px;font-size:14px;line-height:22px;color:#555555;'>"
                + "            Xin chào <strong>" + escapeHtml(contact.getFullName()) + "</strong>,<br/>"
                + "            Cảm ơn bạn đã liên hệ với LUXE Fashion. Đội ngũ CSKH sẽ xem xét và phản hồi bạn qua email này trong thời gian sớm nhất."
                + "          </p>"
                + "          <div style='background:#fafafa;border:1px solid #e5e5e5;border-radius:6px;padding:16px;margin:18px 0;font-size:13px;line-height:21px;color:#333;'>"
                + "            <div style='margin-bottom:6px;'><strong>Chủ đề:</strong> " + escapeHtml(contact.getSubject()) + "</div>"
                + "            <div><strong>Nội dung bạn gửi:</strong><br/>" + escapeHtml(contact.getMessage()) + "</div>"
                + "          </div>"
                + "          <p style='margin:16px 0 0;font-size:13px;color:#777777;'>Nếu cần hỗ trợ khẩn cấp, vui lòng gọi hotline <strong>1800 2026</strong>.</p>"
                + "        </td></tr>"
                + "        <tr><td style='background:#fafafa;padding:18px 30px;border-top:1px solid #eeeeee;text-align:center;font-size:12px;color:#999999;'>"
                + "          © 2026 LUXE Fashion Store. Mọi quyền được bảo lưu."
                + "        </td></tr>"
                + "      </table>"
                + "    </td></tr>"
                + "  </table>"
                + "</body></html>";
    }

    public String buildContactReplyHtml(ContactMessage contact) {
        return "<!DOCTYPE html>"
                + "<html lang='vi'><head><meta charset='UTF-8'></head>"
                + "<body style='margin:0;padding:0;background-color:#f4f5f7;font-family:Arial,Helvetica,sans-serif;color:#333;'>"
                + "  <table width='100%' cellpadding='0' cellspacing='0' style='background-color:#f4f5f7;padding:30px 15px;'>"
                + "    <tr><td align='center'>"
                + "      <table width='100%' cellpadding='0' cellspacing='0' style='max-width:560px;background:#ffffff;border-radius:10px;overflow:hidden;border:1px solid #e5e5e5;'>"
                + "        <tr><td style='background:#111111;padding:24px 30px;text-align:center;'>"
                + "          <h1 style='margin:0;font-size:22px;letter-spacing:4px;color:#ffffff;font-weight:700;'>LUXE FASHION</h1>"
                + "        </td></tr>"
                + "        <tr><td style='padding:32px 30px;'>"
                + "          <h2 style='margin:0 0 14px;font-size:18px;color:#111111;'>Phản hồi từ đội ngũ LUXE Fashion</h2>"
                + "          <p style='margin:0 0 16px;font-size:14px;line-height:22px;color:#555555;'>"
                + "            Xin chào <strong>" + escapeHtml(contact.getFullName()) + "</strong>,<br/>"
                + "            Về yêu cầu <strong>" + escapeHtml(contact.getSubject()) + "</strong> của bạn, LUXE Fashion xin phản hồi như sau:"
                + "          </p>"
                + "          <div style='background:#ffffff;border:1px solid #111111;border-radius:6px;padding:16px;margin:18px 0;font-size:14px;line-height:22px;color:#111111;'>"
                +              escapeHtml(contact.getAdminReply())
                + "          </div>"
                + "          <div style='background:#fafafa;border:1px solid #eeeeee;border-radius:6px;padding:14px;margin:16px 0;font-size:12px;line-height:19px;color:#666666;'>"
                + "            <div style='font-weight:600;margin-bottom:4px;'>Tin nhắn trước đó của bạn:</div>"
                +              escapeHtml(contact.getMessage())
                + "          </div>"
                + "          <p style='margin:16px 0 0;font-size:13px;color:#777777;'>Trân trọng,<br/><strong>Đội ngũ Chăm sóc Khách hàng LUXE Fashion</strong></p>"
                + "        </td></tr>"
                + "        <tr><td style='background:#fafafa;padding:18px 30px;border-top:1px solid #eeeeee;text-align:center;font-size:12px;color:#999999;'>"
                + "          © 2026 LUXE Fashion Store. Mọi quyền được bảo lưu."
                + "        </td></tr>"
                + "      </table>"
                + "    </td></tr>"
                + "  </table>"
                + "</body></html>";
    }

    private String escapeHtml(String input) {
        if (input == null) {
            return "";
        }
        return input
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;")
                .replace("\n", "<br/>");
    }
}

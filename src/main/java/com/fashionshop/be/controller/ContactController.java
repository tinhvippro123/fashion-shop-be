package com.fashionshop.be.controller;

import com.fashionshop.be.domain.enums.ContactStatus;
import com.fashionshop.be.dto.ContactDtos;
import com.fashionshop.be.dto.response.ApiResponse;
import com.fashionshop.be.service.ContactService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ContactController {

    private final ContactService contactService;

    // ================= PUBLIC ENDPOINT =================

    @PostMapping("/contact")
    public ApiResponse<ContactDtos.ContactResponseDto> submitContact(
            @Valid @RequestBody ContactDtos.CreateContactRequest request
    ) {
        return ApiResponse.ok(
                "Đã gửi yêu cầu liên hệ thành công. Chúng tôi sẽ phản hồi sớm nhất qua email!",
                contactService.submitContact(request)
        );
    }

    // ================= ADMIN ENDPOINTS =================

    @GetMapping("/admin/contacts")
    public ApiResponse<List<ContactDtos.ContactResponseDto>> getAllContacts(
            @RequestParam(required = false) ContactStatus status
    ) {
        return ApiResponse.ok(contactService.getAllContactsAdmin(status));
    }

    @PostMapping("/admin/contacts/{id}/reply")
    public ApiResponse<ContactDtos.ContactResponseDto> replyContact(
            @PathVariable Long id,
            @Valid @RequestBody ContactDtos.ReplyContactRequest request
    ) {
        return ApiResponse.ok("Đã gửi phản hồi qua email cho khách hàng", contactService.replyContact(id, request));
    }

    @DeleteMapping("/admin/contacts/{id}")
    public ApiResponse<Void> deleteContact(@PathVariable Long id) {
        contactService.deleteContact(id);
        return ApiResponse.ok("Đã xóa yêu cầu liên hệ", null);
    }
}

package com.fashionshop.be;

import com.fashionshop.be.config.DataInitializer;
import com.fashionshop.be.domain.enums.ContactStatus;
import com.fashionshop.be.dto.ContactDtos;
import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
import com.fashionshop.be.exception.ResourceNotFoundException;
import com.fashionshop.be.service.ContactService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class ContactIntegrationTest {

    @Autowired
    private ContactService contactService;

    @Autowired
    private DataInitializer dataInitializer;

    @Test
    void reRunningDataInitializerOnPopulatedDatabaseMustPreserveContactMessagesTable() {
        ContactDtos.ContactResponseDto beforeRestart = contactService.submitContact(
                new ContactDtos.CreateContactRequest(
                        "Trần Minh Khôi",
                        "khoi@example.com",
                        "0909111222",
                        "Kiểm tra khởi động lại",
                        "Dữ liệu liên hệ phải còn nguyên vẹn sau khi DataInitializer chạy lại trên DB đã có user."
                )
        );
        assertNotNull(beforeRestart.getId());

        // Simulate 2nd application startup where userRepository.count() > 0 triggers sanitizeLegacyDataIfNeeded()
        dataInitializer.run();

        List<ContactDtos.ContactResponseDto> afterRestart = contactService.getAllContactsAdmin(null);
        assertTrue(afterRestart.stream().anyMatch(c -> c.getId().equals(beforeRestart.getId())));
    }

    @Test
    void contactSubmitAdminReplyAndDeleteLifecycle() {
        ContactDtos.ContactResponseDto created = contactService.submitContact(
                new ContactDtos.CreateContactRequest(
                        "Nguyễn Lan Anh",
                        "lananh@example.com",
                        "0912345678",
                        "Tư vấn chọn size",
                        "Mình cao 1m62 nặng 52kg nên mặc size S hay M ạ?"
                )
        );
        assertNotNull(created.getId());
        assertEquals(ContactStatus.NEW, created.getStatus());

        List<ContactDtos.ContactResponseDto> newContacts = contactService.getAllContactsAdmin(ContactStatus.NEW);
        assertTrue(newContacts.stream().anyMatch(c -> c.getId().equals(created.getId())));

        // Empty reply must throw BusinessException with CONTACT_REPLY_EMPTY
        BusinessException emptyEx = assertThrows(
                BusinessException.class,
                () -> contactService.replyContact(created.getId(), new ContactDtos.ReplyContactRequest("   "))
        );
        assertEquals(ErrorCode.CONTACT_REPLY_EMPTY, emptyEx.getErrorCode());

        // Valid reply transitions status to REPLIED
        ContactDtos.ContactResponseDto replied = contactService.replyContact(
                created.getId(),
                new ContactDtos.ReplyContactRequest("Chào bạn, với số đo này bạn mặc size M sẽ vừa vặn và thoải mái nhất ạ!")
        );
        assertEquals(ContactStatus.REPLIED, replied.getStatus());
        assertNotNull(replied.getRepliedAt());

        // Delete & verify ResourceNotFoundException on subsequent access
        contactService.deleteContact(created.getId());
        ResourceNotFoundException notFoundEx = assertThrows(
                ResourceNotFoundException.class,
                () -> contactService.deleteContact(created.getId())
        );
        assertEquals(ErrorCode.CONTACT_NOT_FOUND, notFoundEx.getErrorCode());
    }
}

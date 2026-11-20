package com.fashionshop.be.service;

import com.fashionshop.be.domain.entity.ContactMessage;
import com.fashionshop.be.domain.enums.ContactStatus;
import com.fashionshop.be.dto.ContactDtos;
import com.fashionshop.be.exception.ErrorCode;
import com.fashionshop.be.exception.ResourceNotFoundException;
import com.fashionshop.be.repository.ContactMessageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ContactService {

    private final ContactMessageRepository contactMessageRepository;
    private final EmailService emailService;

    @Transactional
    public ContactDtos.ContactResponseDto submitContact(ContactDtos.CreateContactRequest request) {
        ContactMessage contact = ContactMessage.builder()
                .fullName(request.getFullName().trim())
                .email(request.getEmail().trim().toLowerCase())
                .phone(request.getPhone() != null && !request.getPhone().isBlank() ? request.getPhone().trim() : null)
                .subject(request.getSubject().trim())
                .message(request.getMessage().trim())
                .status(ContactStatus.NEW)
                .build();

        ContactMessage saved = contactMessageRepository.save(contact);
        emailService.sendContactConfirmationEmail(saved);
        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public List<ContactDtos.ContactResponseDto> getAllContactsAdmin(ContactStatus status) {
        List<ContactMessage> list = (status != null)
                ? contactMessageRepository.findByStatusOrderByCreatedAtDesc(status)
                : contactMessageRepository.findAllByOrderByCreatedAtDesc();
        return list.stream().map(this::toDto).toList();
    }

    @Transactional
    public ContactDtos.ContactResponseDto replyContact(Long id, ContactDtos.ReplyContactRequest request) {
        ContactMessage contact = contactMessageRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.CONTACT_NOT_FOUND));

        contact.reply(request.getReply());
        ContactMessage saved = contactMessageRepository.save(contact);
        emailService.sendContactReplyEmail(saved);
        return toDto(saved);
    }

    @Transactional
    public void deleteContact(Long id) {
        ContactMessage contact = contactMessageRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.CONTACT_NOT_FOUND));
        contactMessageRepository.delete(contact);
    }

    private ContactDtos.ContactResponseDto toDto(ContactMessage contact) {
        return ContactDtos.ContactResponseDto.builder()
                .id(contact.getId())
                .fullName(contact.getFullName())
                .email(contact.getEmail())
                .phone(contact.getPhone())
                .subject(contact.getSubject())
                .message(contact.getMessage())
                .status(contact.getStatus())
                .adminReply(contact.getAdminReply())
                .repliedAt(contact.getRepliedAt())
                .createdAt(contact.getCreatedAt())
                .build();
    }
}

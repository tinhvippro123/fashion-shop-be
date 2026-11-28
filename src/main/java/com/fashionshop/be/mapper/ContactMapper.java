package com.fashionshop.be.mapper;

import com.fashionshop.be.domain.entity.ContactMessage;
import com.fashionshop.be.dto.ContactDtos;
import org.springframework.stereotype.Component;

/**
 * Pure Single Responsibility Mapper:
 * Converts ContactMessage domain entities into ContactResponseDto with zero Repository dependencies.
 */
@Component
public class ContactMapper {

    public ContactDtos.ContactResponseDto toDto(ContactMessage contact) {
        if (contact == null) {
            return null;
        }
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

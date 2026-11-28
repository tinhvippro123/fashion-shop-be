package com.fashionshop.be.service;

import com.fashionshop.be.domain.entity.Color;
import com.fashionshop.be.domain.entity.Size;
import com.fashionshop.be.dto.CatalogDtos;
import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
import com.fashionshop.be.exception.ResourceNotFoundException;
import com.fashionshop.be.repository.ColorRepository;
import com.fashionshop.be.repository.ProductColorRepository;
import com.fashionshop.be.repository.ProductVariantRepository;
import com.fashionshop.be.repository.SizeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Single Responsibility Service:
 * Manages product attributes (Color, Size) and option suggestions.
 */
@Service
@RequiredArgsConstructor
public class AttributeService {

    private final ColorRepository colorRepository;
    private final SizeRepository sizeRepository;
    private final ProductColorRepository productColorRepository;
    private final ProductVariantRepository productVariantRepository;
    private final ColorHexResolver colorHexResolver;

    @Transactional(readOnly = true)
    public List<CatalogDtos.ColorDto> getAllColors() {
        return colorRepository.findAllByOrderByIdAsc().stream()
                .map(c -> CatalogDtos.ColorDto.builder().id(c.getId()).name(c.getName()).hexCode(c.getHexCode()).build())
                .toList();
    }

    @Transactional
    public CatalogDtos.ColorDto createColor(CatalogDtos.ColorDto dto) {
        if (dto == null || dto.getName() == null || dto.getName().isBlank()) {
            throw new BusinessException(ErrorCode.COLOR_NAME_EMPTY);
        }
        String trimmed = dto.getName().trim();
        if (colorRepository.findByNameIgnoreCase(trimmed).isPresent()) {
            throw new BusinessException(ErrorCode.COLOR_ALREADY_EXISTS);
        }
        String hex = (dto.getHexCode() != null && !dto.getHexCode().isBlank())
                ? dto.getHexCode().trim()
                : colorHexResolver.resolveColorHex(trimmed);

        Color color = colorRepository.save(Color.builder()
                .name(trimmed)
                .hexCode(hex)
                .build());
        return CatalogDtos.ColorDto.builder().id(color.getId()).name(color.getName()).hexCode(color.getHexCode()).build();
    }

    @Transactional
    public CatalogDtos.ColorDto updateColor(Long id, CatalogDtos.ColorDto dto) {
        Color color = colorRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.COLOR_NOT_FOUND));

        if (dto.getName() != null && !dto.getName().isBlank()) {
            String trimmed = dto.getName().trim();
            colorRepository.findByNameIgnoreCase(trimmed)
                    .ifPresent(existing -> {
                        if (!existing.getId().equals(id)) {
                            throw new BusinessException(ErrorCode.COLOR_ALREADY_EXISTS);
                        }
                    });
        }
        color.updateDetails(dto.getName(), dto.getHexCode());

        Color updated = colorRepository.save(color);
        return CatalogDtos.ColorDto.builder().id(updated.getId()).name(updated.getName()).hexCode(updated.getHexCode()).build();
    }

    @Transactional
    public void deleteColor(Long id) {
        Color color = colorRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.COLOR_NOT_FOUND));
        if (productColorRepository.existsByColorId(id)) {
            throw new BusinessException(ErrorCode.COLOR_IN_USE);
        }
        colorRepository.delete(color);
    }

    @Transactional(readOnly = true)
    public List<CatalogDtos.SizeDto> getAllSizes() {
        return sizeRepository.findAllByOrderBySortOrderAscIdAsc().stream()
                .map(s -> CatalogDtos.SizeDto.builder().id(s.getId()).name(s.getName()).sortOrder(s.getSortOrder()).build())
                .toList();
    }

    @Transactional
    public CatalogDtos.SizeDto createSize(CatalogDtos.SizeDto dto) {
        if (dto == null || dto.getName() == null || dto.getName().isBlank()) {
            throw new BusinessException(ErrorCode.SIZE_NAME_EMPTY);
        }
        String trimmed = dto.getName().trim().toUpperCase(Locale.ROOT);
        if (sizeRepository.findByNameIgnoreCase(trimmed).isPresent()) {
            throw new BusinessException(ErrorCode.SIZE_ALREADY_EXISTS);
        }
        int order = dto.getSortOrder() > 0 ? dto.getSortOrder() : 10;
        Size size = sizeRepository.save(Size.builder().name(trimmed).sortOrder(order).build());
        return CatalogDtos.SizeDto.builder().id(size.getId()).name(size.getName()).sortOrder(size.getSortOrder()).build();
    }

    @Transactional
    public CatalogDtos.SizeDto updateSize(Long id, CatalogDtos.SizeDto dto) {
        Size size = sizeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.SIZE_NOT_FOUND));

        if (dto.getName() != null && !dto.getName().isBlank()) {
            String trimmed = dto.getName().trim().toUpperCase(Locale.ROOT);
            sizeRepository.findByNameIgnoreCase(trimmed)
                    .ifPresent(existing -> {
                        if (!existing.getId().equals(id)) {
                            throw new BusinessException(ErrorCode.SIZE_ALREADY_EXISTS);
                        }
                    });
        }
        size.updateDetails(dto.getName(), dto.getSortOrder());

        Size updated = sizeRepository.save(size);
        return CatalogDtos.SizeDto.builder().id(updated.getId()).name(updated.getName()).sortOrder(updated.getSortOrder()).build();
    }

    @Transactional
    public void deleteSize(Long id) {
        Size size = sizeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.SIZE_NOT_FOUND));
        if (productVariantRepository.existsBySizeId(id)) {
            throw new BusinessException(ErrorCode.SIZE_IN_USE);
        }
        sizeRepository.delete(size);
    }

    @Transactional(readOnly = true)
    public CatalogDtos.OptionSuggestionsDto getOptionSuggestions() {
        List<String> colorNames = colorRepository.findAllByOrderByIdAsc().stream().map(Color::getName).toList();
        List<String> sizeNames = sizeRepository.findAllByOrderBySortOrderAscIdAsc().stream().map(Size::getName).toList();
        Map<String, List<String>> values = new LinkedHashMap<>();
        values.put("Màu sắc", colorNames);
        values.put("Kích thước", sizeNames);
        return CatalogDtos.OptionSuggestionsDto.builder()
                .names(List.of("Màu sắc", "Kích thước"))
                .values(values)
                .build();
    }

    @Transactional
    public Color getOrCreateColor(String name) {
        String trimmed = (name == null || name.isBlank()) ? "Đen" : name.trim();
        return colorRepository.findByNameIgnoreCase(trimmed)
                .map(existing -> {
                    String betterHex = colorHexResolver.resolveColorHex(trimmed);
                    if (!betterHex.equalsIgnoreCase(existing.getHexCode())) {
                        existing.updateHexCode(betterHex);
                        return colorRepository.save(existing);
                    }
                    return existing;
                })
                .orElseGet(() -> colorRepository.save(Color.builder()
                        .name(trimmed)
                        .hexCode(colorHexResolver.resolveColorHex(trimmed))
                        .build()));
    }

    @Transactional
    public Map<String, Color> resolveOrCreateColors(Collection<String> rawNames) {
        Map<String, Color> byLowerName = new HashMap<>();
        for (Color existing : colorRepository.findAllByOrderByIdAsc()) {
            byLowerName.put(existing.getName().trim().toLowerCase(Locale.ROOT), existing);
        }
        if (rawNames == null || rawNames.isEmpty()) {
            return byLowerName;
        }
        for (String raw : rawNames) {
            String trimmed = (raw == null || raw.isBlank()) ? "Đen" : raw.trim();
            String key = trimmed.toLowerCase(Locale.ROOT);
            Color existing = byLowerName.get(key);
            if (existing != null) {
                String betterHex = colorHexResolver.resolveColorHex(trimmed);
                if (!betterHex.equalsIgnoreCase(existing.getHexCode())) {
                    existing.updateHexCode(betterHex);
                    byLowerName.put(key, colorRepository.save(existing));
                }
            } else {
                Color created = colorRepository.save(Color.builder()
                        .name(trimmed)
                        .hexCode(colorHexResolver.resolveColorHex(trimmed))
                        .build());
                byLowerName.put(key, created);
            }
        }
        return byLowerName;
    }

    @Transactional
    public Size getOrCreateSize(String name) {
        String trimmed = (name == null || name.isBlank()) ? "M" : name.trim().toUpperCase(Locale.ROOT);
        return sizeRepository.findByNameIgnoreCase(trimmed)
                .orElseGet(() -> sizeRepository.save(
                        Size.builder().name(trimmed).sortOrder(resolveDefaultSizeOrder(trimmed)).build()
                ));
    }

    @Transactional
    public Map<String, Size> resolveOrCreateSizes(Collection<String> rawNames) {
        Map<String, Size> byUpperName = new HashMap<>();
        for (Size existing : sizeRepository.findAllByOrderBySortOrderAscIdAsc()) {
            byUpperName.put(existing.getName().trim().toUpperCase(Locale.ROOT), existing);
        }
        if (rawNames == null || rawNames.isEmpty()) {
            return byUpperName;
        }
        for (String raw : rawNames) {
            String trimmed = (raw == null || raw.isBlank()) ? "M" : raw.trim().toUpperCase(Locale.ROOT);
            if (!byUpperName.containsKey(trimmed)) {
                Size created = sizeRepository.save(
                        Size.builder().name(trimmed).sortOrder(resolveDefaultSizeOrder(trimmed)).build()
                );
                byUpperName.put(trimmed, created);
            }
        }
        return byUpperName;
    }

    private int resolveDefaultSizeOrder(String upperSizeName) {
        return switch (upperSizeName) {
            case "XS" -> 1;
            case "S" -> 2;
            case "M" -> 3;
            case "L" -> 4;
            case "XL" -> 5;
            case "XXL" -> 6;
            default -> 10;
        };
    }
}

package com.fashionshop.be.service;

import com.fashionshop.be.domain.entity.Category;
import com.fashionshop.be.dto.CatalogDtos;
import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
import com.fashionshop.be.exception.ResourceNotFoundException;
import com.fashionshop.be.mapper.CatalogMapper;
import com.fashionshop.be.repository.CategoryRepository;
import com.fashionshop.be.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Single Responsibility Service:
 * Manages hierarchical Category CRUD and delegates recursive tree traversal to the Category Composite entity.
 */
@Service
@RequiredArgsConstructor
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final CatalogMapper catalogMapper;

    @Transactional(readOnly = true)
    public List<CatalogDtos.CategoryDto> getCategoryTree() {
        Map<Long, Long> directCounts = loadDirectProductCounts();
        return categoryRepository.findByParentIsNullOrderByIdAsc()
                .stream()
                .filter(Category::isActive)
                .map(c -> catalogMapper.toCategoryTreeDto(c, directCounts))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CatalogDtos.CategoryDto> getAllCategoriesFlat() {
        Map<Long, Long> directCounts = loadDirectProductCounts();
        return categoryRepository.findAllByOrderByIdAsc()
                .stream()
                .map(c -> catalogMapper.toCategoryFlatDto(c, directCounts))
                .toList();
    }

    @Transactional
    public CatalogDtos.CategoryDto createCategory(CatalogDtos.CategoryUpsertRequest request) {
        String slug = (request.getSlug() == null || request.getSlug().isBlank())
                ? SlugUtils.toSlug(request.getName())
                : SlugUtils.toSlug(request.getSlug());
        if (slug.length() > 54) {
            slug = slug.substring(0, 54).replaceAll("-+$", "");
        }
        if (categoryRepository.existsBySlug(slug)) {
            slug = slug + "-" + (System.currentTimeMillis() % 10000);
        }
        Category parent = request.getParentId() == null ? null :
                categoryRepository.findById(request.getParentId())
                        .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.PARENT_CATEGORY_NOT_FOUND));

        Category category = Category.builder()
                .name(request.getName().trim())
                .slug(slug)
                .description(request.getDescription())
                .parent(parent)
                .isActive(request.getIsActive() == null || request.getIsActive())
                .build();
        Category saved = categoryRepository.save(category);
        return catalogMapper.toCategoryTreeDto(saved, loadDirectProductCounts());
    }

    @Transactional
    public CatalogDtos.CategoryDto updateCategory(Long id, CatalogDtos.CategoryUpsertRequest request) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.CATEGORY_NOT_FOUND));
        String resolvedSlug = (request.getSlug() != null && !request.getSlug().isBlank())
                ? SlugUtils.toSlug(request.getSlug())
                : null;
        category.updateDetails(request.getName(), resolvedSlug, request.getDescription(), request.getIsActive());
        if (request.getParentId() != null) {
            Category parent = categoryRepository.findById(request.getParentId())
                    .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.PARENT_CATEGORY_NOT_FOUND));
            category.assignParent(parent);
        } else {
            category.assignParent(null);
        }
        Category saved = categoryRepository.save(category);
        return catalogMapper.toCategoryTreeDto(saved, loadDirectProductCounts());
    }

    private Map<Long, Long> loadDirectProductCounts() {
        return productRepository.countProductsGroupedByCategoryId().stream()
                .filter(row -> row != null && row.length >= 2 && row[0] != null && row[1] != null)
                .collect(Collectors.toMap(
                        row -> ((Number) row[0]).longValue(),
                        row -> ((Number) row[1]).longValue(),
                        (a, b) -> a
                ));
    }

    @Transactional
    public void deleteCategory(Long id) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.CATEGORY_NOT_FOUND));
        if (!category.getChildren().isEmpty()) {
            throw new BusinessException(ErrorCode.CATEGORY_HAS_CHILDREN);
        }
        if (productRepository.countByCategoryId(id) > 0) {
            throw new BusinessException(ErrorCode.CATEGORY_HAS_PRODUCTS);
        }
        categoryRepository.delete(category);
    }

    @Transactional(readOnly = true)
    public Category resolveCategoryByIdOrSlug(String idOrSlug) {
        if (idOrSlug == null || idOrSlug.isBlank()) {
            return categoryRepository.findAllByOrderByIdAsc().stream().findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.CATEGORY_NOT_FOUND));
        }
        try {
            Long id = Long.parseLong(idOrSlug.trim());
            return categoryRepository.findById(id)
                    .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.CATEGORY_NOT_FOUND));
        } catch (NumberFormatException ignored) {
            return categoryRepository.findBySlug(idOrSlug.trim())
                    .orElseGet(() -> categoryRepository.findAllByOrderByIdAsc().stream()
                            .filter(c -> c.getName().equalsIgnoreCase(idOrSlug.trim()))
                            .findFirst()
                            .orElseGet(() -> categoryRepository.findAllByOrderByIdAsc().stream().findFirst()
                                    .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.CATEGORY_NOT_FOUND))));
        }
    }

    @Transactional(readOnly = true)
    public Set<Long> resolveCategoryFilterIds(String slug) {
        if (slug == null || slug.isBlank()) {
            return Set.of();
        }
        String cleanSlug = slug.trim();
        return categoryRepository.findAllByOrderByIdAsc().stream()
                .filter(c -> c.getId() != null && c.belongsToRoot(cleanSlug))
                .map(Category::getId)
                .collect(Collectors.toCollection(java.util.LinkedHashSet::new));
    }
}

package com.fashionshop.be.service;

import com.fashionshop.be.domain.entity.Category;
import com.fashionshop.be.dto.CatalogDtos;
import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
import com.fashionshop.be.exception.ResourceNotFoundException;
import com.fashionshop.be.repository.CategoryRepository;
import com.fashionshop.be.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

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
        return categoryRepository.findByParentIsNullOrderByIdAsc()
                .stream()
                .filter(Category::isActive)
                .map(catalogMapper::toCategoryTreeDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CatalogDtos.CategoryDto> getAllCategoriesFlat() {
        return categoryRepository.findAllByOrderByIdAsc()
                .stream()
                .map(catalogMapper::toCategoryFlatDto)
                .toList();
    }

    @Transactional
    public CatalogDtos.CategoryDto createCategory(CatalogDtos.CategoryUpsertRequest request) {
        String slug = (request.getSlug() == null || request.getSlug().isBlank())
                ? SlugUtils.toSlug(request.getName())
                : SlugUtils.toSlug(request.getSlug());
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
        return catalogMapper.toCategoryTreeDto(saved);
    }

    @Transactional
    public CatalogDtos.CategoryDto updateCategory(Long id, CatalogDtos.CategoryUpsertRequest request) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.CATEGORY_NOT_FOUND));
        category.setName(request.getName().trim());
        if (request.getSlug() != null && !request.getSlug().isBlank()) {
            category.setSlug(SlugUtils.toSlug(request.getSlug()));
        }
        category.setDescription(request.getDescription());
        if (request.getParentId() != null && !request.getParentId().equals(id)) {
            Category parent = categoryRepository.findById(request.getParentId())
                    .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.PARENT_CATEGORY_NOT_FOUND));
            category.setParent(parent);
        } else if (request.getParentId() == null) {
            category.setParent(null);
        }
        if (request.getIsActive() != null) {
            category.setActive(request.getIsActive());
        }
        return catalogMapper.toCategoryTreeDto(categoryRepository.save(category));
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
        return categoryRepository.findBySlug(slug.trim())
                .map(Category::collectSubtreeIds)
                .orElse(Set.of());
    }
}

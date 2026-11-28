package com.fashionshop.be.domain.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Entity
@Table(name = "product_colors")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductColor extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "color_id", nullable = false)
    private Color color;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Getter(AccessLevel.NONE)
    @OneToMany(mappedBy = "productColor", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("displayOrder ASC, id ASC")
    private List<ProductImage> images = new ArrayList<>();

    @Getter(AccessLevel.NONE)
    @OneToMany(mappedBy = "productColor", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<ProductVariant> variants = new ArrayList<>();

    @Builder
    private ProductColor(Product product, Color color, Boolean isActive) {
        this.product = product;
        this.color = color;
        this.isActive = isActive == null || isActive;
        this.images = new ArrayList<>();
        this.variants = new ArrayList<>();
    }

    void assignToProduct(Product product) {
        this.product = product;
    }

    public void activate() {
        this.isActive = true;
    }

    public void deactivate() {
        this.isActive = false;
    }

    public List<ProductImage> getImages() {
        return Collections.unmodifiableList(this.images);
    }

    public List<ProductVariant> getVariants() {
        return Collections.unmodifiableList(this.variants);
    }

    public void addImage(ProductImage image) {
        image.assignToProductColor(this);
        this.images.add(image);
    }

    public void addUniqueImageUrl(String imageUrl) {
        if (imageUrl == null || imageUrl.isBlank()) {
            return;
        }
        String trimmed = imageUrl.trim();
        boolean alreadyPresent = this.images.stream()
                .anyMatch(img -> trimmed.equals(img.getImageUrl()));
        if (!alreadyPresent) {
            addImage(ProductImage.builder()
                    .imageUrl(trimmed)
                    .displayOrder(this.images.size())
                    .build());
        }
    }

    public Optional<ProductVariant> findVariantByIdOrSizeName(Long variantId, String sizeName) {
        if (variantId != null) {
            for (ProductVariant ev : this.variants) {
                if (variantId.equals(ev.getId())) {
                    return Optional.of(ev);
                }
            }
        }
        if (sizeName != null && !sizeName.isBlank()) {
            String targetSize = sizeName.trim();
            for (ProductVariant ev : this.variants) {
                if (ev.getSize() != null
                        && ev.getSize().getName() != null
                        && ev.getSize().getName().equalsIgnoreCase(targetSize)) {
                    return Optional.of(ev);
                }
            }
        }
        return Optional.empty();
    }

    public void clearImages() {
        this.images.clear();
    }

    public void replaceImages(List<String> imageUrls) {
        this.images.clear();
        if (imageUrls == null) {
            return;
        }
        int order = 0;
        for (String url : imageUrls) {
            if (url != null && !url.isBlank()) {
                addImage(ProductImage.builder()
                        .imageUrl(url.trim())
                        .displayOrder(order++)
                        .build());
            }
        }
    }

    public void addVariant(ProductVariant variant) {
        variant.assignToProductColor(this);
        this.variants.add(variant);
    }

    public void removeVariant(ProductVariant variant) {
        if (this.variants.remove(variant)) {
            variant.assignToProductColor(null);
        }
    }
}

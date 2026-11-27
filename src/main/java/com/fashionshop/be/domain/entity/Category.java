package com.fashionshop.be.domain.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Composite Pattern Entity:
 * Models recursive multi-level category hierarchy with encapsulated subtree operations.
 */
@Entity
@Table(name = "categories")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Category extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    private Category parent;

    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    @OneToMany(mappedBy = "parent", cascade = CascadeType.ALL)
    private List<Category> children = new ArrayList<>();

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, unique = true, length = 150)
    private String slug;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Builder
    private Category(Category parent, String name, String slug, String description, Boolean isActive) {
        this.parent = parent;
        this.name = name;
        this.slug = slug;
        this.description = description;
        this.isActive = isActive == null || isActive;
        this.children = new ArrayList<>();
    }

    public List<Category> getChildren() {
        return Collections.unmodifiableList(this.children);
    }

    public void addChild(Category child) {
        if (child == null) {
            return;
        }
        child.setParent(this);
        if (!this.children.contains(child)) {
            this.children.add(child);
        }
    }

    public Set<Long> collectSubtreeIds() {
        Set<Long> ids = new LinkedHashSet<>();
        collectIdsRecursive(ids);
        return ids;
    }

    private void collectIdsRecursive(Set<Long> accumulator) {
        if (this.getId() != null) {
            accumulator.add(this.getId());
        }
        for (Category child : this.children) {
            child.collectIdsRecursive(accumulator);
        }
    }

    public boolean belongsToRoot(String rootSlug) {
        if (rootSlug == null || rootSlug.isBlank()) {
            return false;
        }
        if (rootSlug.equalsIgnoreCase(this.slug)) {
            return true;
        }
        return this.parent != null && this.parent.belongsToRoot(rootSlug);
    }
}

package com.fashionshop.be.domain.entity;

import com.fashionshop.be.exception.BusinessException;
import com.fashionshop.be.exception.ErrorCode;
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

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Composite Pattern Entity:
 * Models recursive multi-level category hierarchy with cycle-safe parent assignment and subtree operations.
 */
@Entity
@Table(name = "categories")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Category extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    private Category parent;

    @Getter(AccessLevel.NONE)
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
        this.children = new ArrayList<>();
        assignParent(parent);
        this.name = name;
        this.slug = slug;
        this.description = description;
        this.isActive = isActive == null || isActive;
    }

    public List<Category> getChildren() {
        return Collections.unmodifiableList(this.children);
    }

    public void updateDetails(String newName, String newSlug, String newDescription, Boolean active) {
        if (newName == null || newName.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        this.name = newName.trim();
        if (newSlug != null && !newSlug.isBlank()) {
            this.slug = newSlug.trim();
        }
        this.description = newDescription;
        if (active != null) {
            this.isActive = active;
        }
    }

    public void assignParent(Category newParent) {
        validateNoCycle(newParent);
        this.parent = newParent;
    }

    private void validateNoCycle(Category candidateParent) {
        Category cursor = candidateParent;
        Set<Category> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        while (cursor != null) {
            if (cursor == this || (this.getId() != null && this.getId().equals(cursor.getId()))) {
                throw new BusinessException(ErrorCode.CATEGORY_CYCLE_DETECTED);
            }
            if (!visited.add(cursor)) {
                throw new BusinessException(ErrorCode.CATEGORY_CYCLE_DETECTED);
            }
            cursor = cursor.getParent();
        }
    }

    public void addChild(Category child) {
        if (child == null) {
            return;
        }
        child.assignParent(this);
        if (!this.children.contains(child)) {
            this.children.add(child);
        }
    }

    public Set<Long> collectSubtreeIds() {
        Set<Long> ids = new LinkedHashSet<>();
        Set<Category> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        collectIdsRecursive(ids, visited);
        return ids;
    }

    private void collectIdsRecursive(Set<Long> accumulator, Set<Category> visited) {
        if (!visited.add(this)) {
            return;
        }
        if (this.getId() != null) {
            accumulator.add(this.getId());
        }
        for (Category child : this.children) {
            child.collectIdsRecursive(accumulator, visited);
        }
    }

    public boolean belongsToRoot(String rootSlug) {
        if (rootSlug == null || rootSlug.isBlank()) {
            return false;
        }
        Set<Category> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        Category cursor = this;
        while (cursor != null && visited.add(cursor)) {
            if (rootSlug.equalsIgnoreCase(cursor.slug)) {
                return true;
            }
            cursor = cursor.parent;
        }
        return false;
    }
}

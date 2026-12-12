package com.roshni.livemoreapi.service;

import com.roshni.livemoreapi.dto.request.CategoryRequest;
import com.roshni.livemoreapi.dto.response.CategoryResponse;
import com.roshni.livemoreapi.entity.Category;
import com.roshni.livemoreapi.exception.BadRequestException;
import com.roshni.livemoreapi.exception.ResourceNotFoundException;
import com.roshni.livemoreapi.repository.CategoryRepository;
import com.roshni.livemoreapi.util.SlugUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class CategoryServiceImpl implements CategoryService{
    private final CategoryRepository categoryRepository;

    @Override
    @Transactional(readOnly = true)
    public List<CategoryResponse> getAllCategories() {
        return categoryRepository.findAll().stream().map(CategoryResponse::fromEntity).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public CategoryResponse getCategoryById(Long id) {
        Category category = findCategoryOrThrow(id);
        return CategoryResponse.fromEntity(category);
    }

    @Override
    @Transactional(readOnly = true)
    public CategoryResponse getCategoryBySlug(String slug) {
        Category category = categoryRepository.findBySlug(slug).orElseThrow(
                () -> new ResourceNotFoundException("Category", "slug", slug)
        );

        return CategoryResponse.fromEntity(category);
    }

    @Override
    public CategoryResponse createCategory(CategoryRequest request) {
        String normalizedName = request.getName().trim();

        if(categoryRepository.existsByNameIgnoreCase(normalizedName)) {
            throw new BadRequestException("Category already exists with name: " + normalizedName);
        }

        String uniqueSlug = SlugUtil.generateUniqueSlug(normalizedName, categoryRepository);

        Category category = Category.builder()
                .name(normalizedName)
                .description(request.getDescription())
                .slug(uniqueSlug)
                .build();

        Category savedCategory = categoryRepository.save(category);
        return CategoryResponse.fromEntity(savedCategory);
    }

    @Override
    public CategoryResponse updateCategory(Long id, CategoryRequest request) {
        Category category = findCategoryOrThrow(id);

        if(request.getName() != null && !request.getName().isBlank()) {
            String normalizedName = request.getName().trim();

            if (!normalizedName.equalsIgnoreCase(category.getName())
                    && categoryRepository.existsByNameIgnoreCase(normalizedName)) {
                throw new BadRequestException("Category already exists with name: " + normalizedName);
            }

            if (!normalizedName.equals(category.getName())) {
                category.setName(normalizedName);
                String uniqueSlug = SlugUtil.generateUniqueSlug(normalizedName, categoryRepository);
                category.setSlug(uniqueSlug);
            }
        }

        if(request.getDescription() != null) {
            category.setDescription(request.getDescription());
        }

        Category savedCategory = categoryRepository.save(category);
        return CategoryResponse.fromEntity(savedCategory);
    }

    @Override
    public void deleteCategory(Long id) {
        Category category = findCategoryOrThrow(id);
        categoryRepository.delete(category);
    }

    private Category findCategoryOrThrow(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category", "id", id));
    }
}

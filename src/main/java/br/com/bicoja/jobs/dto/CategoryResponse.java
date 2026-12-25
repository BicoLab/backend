package br.com.bicoja.jobs.dto;

import br.com.bicoja.jobs.Category;

public record CategoryResponse(
        String slug,

        String name) {

    public static CategoryResponse from(Category category) {
        return new CategoryResponse(category.getSlug(), category.getName());
    }
}

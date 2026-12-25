package br.com.bicoja.jobs;

import br.com.bicoja.shared.error.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
public class CategoryService {

    private final CategoryRepository categories;

    public CategoryService(CategoryRepository categories) {
        this.categories = categories;
    }

    @Transactional(readOnly = true)
    public List<Category> list() {
        return categories.findAllByOrderByName();
    }

    /** The categories with these slugs; 400 if any of them does not exist. */
    @Transactional(readOnly = true)
    public List<Category> require(Set<String> slugs) {
        List<Category> found = categories.findAllById(slugs);
        if (found.size() != slugs.size()) {
            throw ApiException.badRequest("Categoria de serviço desconhecida");
        }

        return found;
    }
}

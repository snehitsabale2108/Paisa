package com.paisa.categories;

import com.paisa.common.ApiException;
import com.paisa.common.CurrentUser;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/categories")
public class CategoryController {

    private final CategoryRepository categories;
    private final CategoryService service;

    public CategoryController(CategoryRepository categories, CategoryService service) {
        this.categories = categories;
        this.service = service;
    }

    @GetMapping
    public List<Category> list() {
        return service.visible(CurrentUser.id());
    }

    @PostMapping
    public Category create(@Valid @RequestBody CategoryInput in) {
        Long userId = CurrentUser.id();
        if (CategoryService.idOf(service.visible(userId), in.name().trim(), in.type()) != null) {
            throw new ApiException(409, "You already have a category with this name.");
        }
        Category c = new Category();
        c.setUserId(userId);
        in.copyTo(c);
        return categories.save(c);
    }

    @PutMapping("/{id}")
    public Category update(@PathVariable Long id, @Valid @RequestBody CategoryInput in) {
        Category c = own(id);
        String type = c.getType();
        in.copyTo(c);
        c.setType(type); // old transactions depend on the type, so it never changes
        return categories.save(c);
    }

    @DeleteMapping("/{id}")
    public Map<String, String> delete(@PathVariable Long id) {
        categories.deleteById(own(id).getId());
        return Map.of("message", "Category deleted. Its transactions are now uncategorized.");
    }

    private Category own(Long id) {
        Category c = service.usable(id, CurrentUser.id(), null);
        if (c.getUserId() == null) {
            throw ApiException.badRequest("The built-in categories cannot be changed.");
        }
        return c;
    }
}

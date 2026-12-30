package com.paisa.categories;

import com.paisa.common.ApiException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class CategoryService {

    private final CategoryRepository categories;

    public CategoryService(CategoryRepository categories) {
        this.categories = categories;
    }

    public List<Category> visible(Long userId) {
        return categories.findByUserIdIsNullOrUserIdOrderByNameAsc(userId);
    }

    public Map<Long, Category> byId(Long userId) {
        Map<Long, Category> map = new LinkedHashMap<>();
        for (Category c : visible(userId)) {
            map.put(c.getId(), c);
        }
        return map;
    }

    /** Checks that this person may use the category and that it fits income or expense. */
    public Category usable(Long id, Long userId, String type) {
        Category c = categories.findById(id).orElse(null);
        if (c == null || (c.getUserId() != null && !c.getUserId().equals(userId))) {
            throw ApiException.notFound("The category");
        }
        if (type != null && !type.equals(c.getType())) {
            throw ApiException.badRequest("Choose " + ("INCOME".equals(type) ? "an income" : "a spending") + " category.");
        }
        return c;
    }

    public static Long idOf(Iterable<Category> all, String name, String type) {
        for (Category c : all) {
            if (c.getName().equalsIgnoreCase(name) && c.getType().equals(type)) {
                return c.getId();
            }
        }
        return null;
    }
}

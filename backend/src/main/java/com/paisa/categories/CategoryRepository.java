package com.paisa.categories;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    /** Default categories plus the person's own. */
    List<Category> findByUserIdIsNullOrUserIdOrderByNameAsc(Long userId);

    List<Category> findByUserIdIsNullOrderByTypeAscNameAsc();
}

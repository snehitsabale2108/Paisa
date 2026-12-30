package com.paisa.transactions;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryFeedbackRepository extends JpaRepository<CategoryFeedback, Long> {

    List<CategoryFeedback> findTop300ByUserIdOrderByIdDesc(Long userId);

    List<CategoryFeedback> findTop2000ByOrderByIdDesc();
}

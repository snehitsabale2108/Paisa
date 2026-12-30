package com.paisa.budgets;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BudgetRepository extends JpaRepository<Budget, Long> {

    List<Budget> findByUserId(Long userId);

    List<Budget> findByUserIdAndMonthKey(Long userId, String monthKey);

    Optional<Budget> findByUserIdAndCategoryIdAndMonthKey(Long userId, Long categoryId, String monthKey);

    Optional<Budget> findByIdAndUserId(Long id, Long userId);
}

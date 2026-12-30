package com.paisa.splits;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SplitExpenseRepository extends JpaRepository<SplitExpense, Long> {

    List<SplitExpense> findByUserIdOrderBySplitDateDescIdDesc(Long userId);

    Optional<SplitExpense> findByIdAndUserId(Long id, Long userId);
}

package com.paisa.insights;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MonthlySummaryRepository extends JpaRepository<MonthlySummary, Long> {

    Optional<MonthlySummary> findByUserIdAndMonthKey(Long userId, String monthKey);
}

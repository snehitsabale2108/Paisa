package com.paisa.insights;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PredictionRepository extends JpaRepository<Prediction, Long> {

    List<Prediction> findByUserIdAndMonthKey(Long userId, String monthKey);
}

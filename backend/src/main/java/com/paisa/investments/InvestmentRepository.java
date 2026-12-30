package com.paisa.investments;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InvestmentRepository extends JpaRepository<Investment, Long> {

    List<Investment> findByUserIdOrderByCurrentValueDesc(Long userId);

    List<Investment> findByUserIdAndSipNextLessThanEqual(Long userId, LocalDate date);

    List<Investment> findBySipNextBetween(LocalDate from, LocalDate to);

    Optional<Investment> findByIdAndUserId(Long id, Long userId);
}

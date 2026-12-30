package com.paisa.debts;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DebtRepository extends JpaRepository<Debt, Long> {

    List<Debt> findByUserIdOrderByIdAsc(Long userId);

    Optional<Debt> findByIdAndUserId(Long id, Long userId);
}

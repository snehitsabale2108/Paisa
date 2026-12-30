package com.paisa.bills;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecurringPaymentRepository extends JpaRepository<RecurringPayment, Long> {

    List<RecurringPayment> findByUserIdOrderByNextDueAsc(Long userId);

    List<RecurringPayment> findByUserIdAndActiveTrueAndNextDueLessThanEqualOrderByNextDueAsc(Long userId, LocalDate date);

    List<RecurringPayment> findByActiveTrueAndNextDueBetween(LocalDate from, LocalDate to);

    Optional<RecurringPayment> findByIdAndUserId(Long id, Long userId);
}

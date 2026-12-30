package com.paisa.insights;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AnomalyRepository extends JpaRepository<Anomaly, Long> {

    List<Anomaly> findByUserIdAndStatusOrderByIdDesc(Long userId, String status);

    List<Anomaly> findByUserId(Long userId);

    Optional<Anomaly> findByIdAndUserId(Long id, Long userId);

    boolean existsByTransactionIdAndKind(Long transactionId, String kind);
}

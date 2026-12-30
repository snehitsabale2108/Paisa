package com.paisa.splits;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SplitShareRepository extends JpaRepository<SplitShare, Long> {

    List<SplitShare> findByUserId(Long userId);

    List<SplitShare> findByUserIdAndPersonAndSettledAtIsNull(Long userId, String person);
}

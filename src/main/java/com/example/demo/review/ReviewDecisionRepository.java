package com.example.demo.review;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReviewDecisionRepository extends JpaRepository<ReviewDecision, Long> {

    List<ReviewDecision> findByResponseIdOrderByDecidedAtDescIdDesc(Long responseId);

    long countByUndoneFalse();
}

package com.example.demo.dataset;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QuestionRepository extends JpaRepository<Question, Long> {

    List<Question> findByDatasetIdOrderByIdAsc(Long datasetId);

    List<Question> findByIdInOrderByIdAsc(List<Long> ids);
}

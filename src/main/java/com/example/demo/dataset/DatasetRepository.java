package com.example.demo.dataset;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface DatasetRepository extends JpaRepository<Dataset, Long> {

    boolean existsByName(String name);

    @Query("""
        select new com.example.demo.dataset.DatasetOverview(
            d.id, d.name, d.description, d.sourceFileName, d.createdAt, size(d.questions))
        from Dataset d
        order by d.createdAt desc, d.id desc
        """)
    List<DatasetOverview> findOverviews();
}

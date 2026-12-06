package com.example.demo.activity;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ActivityRepository extends JpaRepository<ActivityEntry, Long> {
    List<ActivityEntry> findTop10ByOrderByCreatedAtDescIdDesc();
}

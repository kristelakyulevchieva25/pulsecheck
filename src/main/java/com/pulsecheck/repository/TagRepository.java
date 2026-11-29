package com.pulsecheck.repository;

import com.pulsecheck.repository.Tag;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TagRepository extends JpaRepository<Tag, Long> {
}
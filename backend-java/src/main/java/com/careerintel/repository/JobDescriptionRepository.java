package com.careerintel.repository;

import com.careerintel.entity.JobDescription;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface JobDescriptionRepository extends JpaRepository<JobDescription, Long> {

    List<JobDescription> findAllByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<JobDescription> findByIdAndUserId(Long id, Long userId);
}

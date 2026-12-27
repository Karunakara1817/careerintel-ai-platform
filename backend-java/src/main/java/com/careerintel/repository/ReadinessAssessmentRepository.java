package com.careerintel.repository;

import com.careerintel.entity.ReadinessAssessment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ReadinessAssessmentRepository extends JpaRepository<ReadinessAssessment, Long> {

    List<ReadinessAssessment> findAllByUserIdOrderByCreatedAtDesc(Long userId);

    List<ReadinessAssessment> findAllByUserIdAndJobDescriptionIdOrderByCreatedAtDesc(Long userId, Long jobDescriptionId);

    Optional<ReadinessAssessment> findByIdAndUserId(Long id, Long userId);
}

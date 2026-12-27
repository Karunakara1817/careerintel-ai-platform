package com.careerintel.repository;

import com.careerintel.entity.ResumeAnalysis;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ResumeAnalysisRepository extends JpaRepository<ResumeAnalysis, Long> {

    List<ResumeAnalysis> findAllByUserIdOrderByCreatedAtDesc(Long userId);

    List<ResumeAnalysis> findAllByUserIdAndJobDescriptionIdOrderByCreatedAtDesc(Long userId, Long jobDescriptionId);

    List<ResumeAnalysis> findAllByUserIdAndResumeIdOrderByCreatedAtDesc(Long userId, Long resumeId);

    Optional<ResumeAnalysis> findByIdAndUserId(Long id, Long userId);

    void deleteAllByJobDescriptionIdAndUserId(Long jobDescriptionId, Long userId);
}

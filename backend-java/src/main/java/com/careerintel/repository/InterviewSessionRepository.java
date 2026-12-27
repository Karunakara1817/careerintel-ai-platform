package com.careerintel.repository;

import com.careerintel.entity.InterviewSession;
import com.careerintel.entity.InterviewStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InterviewSessionRepository extends JpaRepository<InterviewSession, Long> {

    List<InterviewSession> findAllByUserIdOrderByCreatedAtDesc(Long userId);

    List<InterviewSession> findAllByUserIdAndJobDescriptionIdOrderByCreatedAtDesc(Long userId, Long jobDescriptionId);

    Optional<InterviewSession> findByIdAndUserId(Long id, Long userId);

    long countByStatus(InterviewStatus status);
}

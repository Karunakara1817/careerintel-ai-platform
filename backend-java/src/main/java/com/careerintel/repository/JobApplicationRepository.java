package com.careerintel.repository;

import com.careerintel.entity.ApplicationStatus;
import com.careerintel.entity.JobApplication;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface JobApplicationRepository extends JpaRepository<JobApplication, Long> {

    List<JobApplication> findAllByUserIdOrderByUpdatedAtDesc(Long userId);

    List<JobApplication> findAllByUserIdAndStatusOrderByUpdatedAtDesc(Long userId, ApplicationStatus status);

    Optional<JobApplication> findByIdAndUserId(Long id, Long userId);
}

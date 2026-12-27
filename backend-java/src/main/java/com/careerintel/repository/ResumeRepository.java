package com.careerintel.repository;

import com.careerintel.entity.Resume;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ResumeRepository extends JpaRepository<Resume, Long> {

    List<Resume> findAllByUserIdOrderByVersionNumberDesc(Long userId);

    Optional<Resume> findByIdAndUserId(Long id, Long userId);

    Optional<Resume> findByUserIdAndPrimaryResumeTrue(Long userId);

    Optional<Resume> findTopByUserIdOrderByVersionNumberDesc(Long userId);

    long countByUserId(Long userId);

    @Modifying
    @Query("UPDATE Resume r SET r.primaryResume = false WHERE r.user.id = :userId AND r.primaryResume = true")
    void clearPrimaryForUser(@Param("userId") Long userId);
}

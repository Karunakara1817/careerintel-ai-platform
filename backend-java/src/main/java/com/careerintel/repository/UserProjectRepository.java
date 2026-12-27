package com.careerintel.repository;

import com.careerintel.entity.UserProject;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserProjectRepository extends JpaRepository<UserProject, Long> {

    List<UserProject> findAllByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<UserProject> findByIdAndUserId(Long id, Long userId);
}

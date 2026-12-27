package com.careerintel.repository;

import com.careerintel.entity.Role;
import com.careerintel.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    Optional<User> findByResetTokenHash(String resetTokenHash);

    List<User> findAllByOrderByCreatedAtDesc();

    boolean existsByRole(Role role);

    long countByRole(Role role);

    long countByActiveTrue();
}

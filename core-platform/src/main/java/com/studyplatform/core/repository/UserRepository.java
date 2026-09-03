package com.studyplatform.core.repository;

import com.studyplatform.core.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmail(String email);

    /** How a returning Google user is recognised. See {@code User.googleSubject}. */
    Optional<User> findByGoogleSubject(String googleSubject);

    boolean existsByEmail(String email);
}

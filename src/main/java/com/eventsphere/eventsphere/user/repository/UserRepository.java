package com.eventsphere.eventsphere.user.repository;

import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.entity.UserRole;
import com.eventsphere.eventsphere.user.entity.UserStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    Page<User> findByRole(UserRole role, Pageable pageable);

    @Query("select u from User u where (:role is null or u.role = :role) " +
           "and (:status is null or u.status = :status) " +
           "and (:search = '' or lower(u.fullName) like lower(concat('%', :search, '%')) " +
           "or lower(u.email) like lower(concat('%', :search, '%')))")
    Page<User> searchAdminUsers(
            @Param("role") UserRole role,
            @Param("status") UserStatus status,
            @Param("search") String search,
            Pageable pageable
    );

    long countByRole(UserRole role);

    long countByStatus(UserStatus status);
}

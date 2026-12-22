package com.pt.PerformanceTracker.organization.user.repository;

import com.pt.PerformanceTracker.organization.user.entity.UserEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<UserEntity, Long> {

    Optional<UserEntity> findByKeycloakId(String keycloakId);

    Optional<UserEntity> findByEmailIgnoreCase(String email);

    Optional<UserEntity> findByEmployeeId(Long employeeId);

    List<UserEntity> findAllByEnabledTrue();

    boolean existsByKeycloakId(String keycloakId);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmployeeId(Long employeeId);

    /*
     * True when the PMS user linked to this Keycloak account is disabled or its
     * employee is inactive. Unlinked accounts return false (handled elsewhere).
     */
    @Query("select count(u) > 0 from UserEntity u where u.keycloakId = :keycloakId and (u.enabled = false or u.employee.active = false)")
    boolean isDeactivatedByKeycloakId(@Param("keycloakId") String keycloakId);
}
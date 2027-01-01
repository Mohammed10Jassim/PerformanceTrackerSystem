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
     * Whether the PMS user linked to this Keycloak account may use the app: false when the
     * user is disabled or the employee is inactive, empty when no PMS user is linked.
     */
    @Query("select case when u.enabled = false or e.active = false then false else true end from UserEntity u left join u.employee e where u.keycloakId = :keycloakId")
    Optional<Boolean> findAccessByKeycloakId(@Param("keycloakId") String keycloakId);

    /* True once somebody can administer the app with a linked account. */
    @Query("select count(u) > 0 from UserEntity u join u.roles r join u.employee e where u.enabled = true and e.active = true and r.name in ('ADMIN', 'HR_ADMIN')")
    boolean existsActiveAdmin();
}
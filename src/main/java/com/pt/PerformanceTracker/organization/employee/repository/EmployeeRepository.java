package com.pt.PerformanceTracker.organization.employee.repository;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.pt.PerformanceTracker.organization.employee.entity.EmployeeEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.time.LocalDateTime;
import java.util.Optional;

public interface EmployeeRepository extends JpaRepository<EmployeeEntity, Long>, JpaSpecificationExecutor<EmployeeEntity> {

    Optional<EmployeeEntity> findByEmployeeCode(Long employeeCode);

    boolean existsByEmployeeCode(Long employeeCode);

    Optional<EmployeeEntity> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    @Query("select count(a) from ProjectKpaEmployeeEntity a where a.employee.id = :id")
    long countKpaAssignments(@Param("id") Long id);

    @Query("select count(u) from UserEntity u where u.employee.id = :id")
    long countUserAccounts(@Param("id") Long id);

    /** @return 0 when the employee does not exist (any more) */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "update employees set photo_updated_at = :photoUpdatedAt where id = :id", nativeQuery = true)
    int setPhotoUpdatedAt(@Param("id") Long id, @Param("photoUpdatedAt") LocalDateTime photoUpdatedAt);
}

package com.pt.PerformanceTracker.organization.employee.repository;

import com.pt.PerformanceTracker.organization.employee.entity.EmployeePhotoEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface EmployeePhotoRepository extends JpaRepository<EmployeePhotoEntity, Long> {

    Optional<EmployeePhotoEntity> findByEmployeeId(Long employeeId);

    /* Deletes without loading the image first. */
    @Modifying
    @Query("delete from EmployeePhotoEntity p where p.employee.id = :employeeId")
    void deletePhotoOf(@Param("employeeId") Long employeeId);
}

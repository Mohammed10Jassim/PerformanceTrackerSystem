package com.pt.PerformanceTracker.security.access;

import com.pt.PerformanceTracker.organization.user.entity.UserEntity;

public interface AccessScopeService {

    boolean hasVerifiedRole(String roleName);

    boolean isAdmin(UserEntity user);

    boolean isHrAdmin(UserEntity user);

    /** ADMIN or HR_ADMIN. Role check only: does not need a linked PMS user. */
    boolean isAdminOrHrAdmin();

    boolean hasManagementRole(UserEntity user);

    boolean canAccessDepartment(UserEntity user, Long departmentId);

    void validateDepartmentAccess(Long departmentId);
}
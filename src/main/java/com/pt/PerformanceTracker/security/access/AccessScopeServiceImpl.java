package com.pt.PerformanceTracker.security.access;

import com.pt.PerformanceTracker.organization.user.entity.UserEntity;
import com.pt.PerformanceTracker.security.service.CustomUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AccessScopeServiceImpl implements AccessScopeService{

    private final CustomUserService customUserService;
    @Override
    public boolean hasVerifiedRole(String roleName) {

        if (roleName == null || roleName.isBlank()) {
            return false;
        }

        // Keycloak JWT roles are the authorization source of truth.
        // PostgreSQL user-role assignments are retained for legacy/reference purposes only.
        return customUserService.hasRole(roleName);
    }

    @Override
    public boolean isAdmin(UserEntity user) {
        return hasVerifiedRole("ADMIN");
    }

    @Override
    public boolean isHrAdmin(UserEntity user) {return hasVerifiedRole("HR_ADMIN");}

    @Override
    public boolean isAdminOrHrAdmin() {return hasVerifiedRole("ADMIN") || hasVerifiedRole("HR_ADMIN");}

    @Override
    public boolean hasManagementRole(UserEntity user) {
        // Only MANAGER exists as a performance-tracker client role in Keycloak and in the
        // @PreAuthorize lists. PROJECT_MANAGER / PROJECT_LEAD were never defined anywhere.
        return hasVerifiedRole("MANAGER");
    }

    @Override
    public boolean canAccessDepartment(UserEntity user, Long departmentId)
    {
        if (isAdmin(user) || isHrAdmin(user))
        {
            return true;
        }

        if (!hasManagementRole(user))
        {
            return false;
        }

        if (departmentId == null
                || user == null
                || user.getEmployee() == null
                || user.getEmployee().getDepartmentDesignations() == null)
        {
            return false;
        }

        return user.getEmployee().getDepartmentDesignations().stream()
                .anyMatch(departmentDesignation -> departmentDesignation.getDepartment() != null
                        && departmentId.equals(departmentDesignation.getDepartment().getId()));
    }


    @Override
    public void validateDepartmentAccess(Long departmentId)
    {
        UserEntity currentUser = customUserService.getCurrentUser();

        if (!canAccessDepartment(currentUser, departmentId))
        {
            throw new AccessDeniedException("You do not have permission to access this department");
        }
    }
}

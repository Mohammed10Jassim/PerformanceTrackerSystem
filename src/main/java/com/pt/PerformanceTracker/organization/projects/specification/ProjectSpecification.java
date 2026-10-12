package com.pt.PerformanceTracker.organization.projects.specification;

import com.pt.PerformanceTracker.organization.projects.entity.ProjectEntity;
import com.pt.PerformanceTracker.organization.projects.enums.ProjectStatus;
import com.pt.PerformanceTracker.performance.kpaEmployee.entity.ProjectKpaEmployeeEntity;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.util.Set;

public final class ProjectSpecification {

    private ProjectSpecification() {
    }


    public static Specification<ProjectEntity> hasStatus(
            ProjectStatus status) {

        return (root, query, cb) -> {

            if (status == null) {
                return null;
            }

            return cb.equal(
                    root.get("status"),
                    status
            );
        };
    }


    public static Specification<ProjectEntity> isActive(
            boolean activeOnly) {

        return (root, query, cb) -> {

            if (!activeOnly) {
                return null;
            }

            return cb.isTrue(
                    root.get("active")
            );
        };
    }


    public static Specification<ProjectEntity> search(
            String search) {

        return (root, query, cb) -> {

            if (search == null || search.isBlank()) {
                return null;
            }

            String value =
                    "%" + search.trim().toLowerCase() + "%";

            return cb.or(

                    cb.like(
                            cb.lower(
                                    root.get("projectName")
                            ),
                            value
                    ),

                    cb.like(
                            cb.lower(
                                    root.get("description")
                            ),
                            value
                    )
            );
        };
    }


    /*
     * Used for MANAGER scope.
     */
    public static Specification<ProjectEntity> hasDepartmentIds(
            Set<Long> departmentIds) {

        return (root, query, cb) -> {

            if (departmentIds == null || departmentIds.isEmpty()) {
                return null;
            }

            Join<Object, Object> projectDepartment =
                    root.join(
                            "projectDepartments",
                            JoinType.INNER
                    );

            Join<Object, Object> department =
                    projectDepartment.join(
                            "department",
                            JoinType.INNER
                    );

            query.distinct(true);

            return department
                    .get("id")
                    .in(departmentIds);
        };
    }


    /*
     * Used for EMPLOYEE scope.
     *
     * A project is visible to an employee when
     * there is at least one ACTIVE KPA employee
     * assignment under that project.
     *
     * Relationship:
     *
     * Project
     *    ↓
     * ProjectDepartment
     *    ↓
     * ProjectKRA
     *    ↓
     * ProjectKPA
     *    ↓
     * ProjectKpaEmployee
     *    ↓
     * Employee
     */
    public static Specification<ProjectEntity> hasEmployeeAssignment(
            Long employeeId) {

        return (root, query, cb) -> {

            if (employeeId == null) {
                return null;
            }

            Subquery<Long> subquery =
                    query.subquery(Long.class);

            Root<ProjectKpaEmployeeEntity> assignment =
                    subquery.from(ProjectKpaEmployeeEntity.class);

            Join<Object, Object> projectKpa =
                    assignment.join(
                            "projectKpa",
                            JoinType.INNER
                    );

            Join<Object, Object> projectKra =
                    projectKpa.join(
                            "projectKra",
                            JoinType.INNER
                    );

            Join<Object, Object> projectDepartment =
                    projectKra.join(
                            "projectDepartment",
                            JoinType.INNER
                    );

            Join<Object, Object> project =
                    projectDepartment.join(
                            "project",
                            JoinType.INNER
                    );

            subquery.select(
                    project.get("id")
            );

            subquery.where(
                    cb.and(

                            cb.equal(
                                    assignment
                                            .get("employee")
                                            .get("id"),
                                    employeeId
                            ),

                            cb.isTrue(
                                    assignment.get("active")
                            ),

                            cb.equal(
                                    project.get("id"),
                                    root.get("id")
                            )
                    )
            );

            return cb.exists(subquery);
        };
    }
}
package com.pt.PerformanceTracker.performance;

import com.pt.PerformanceTracker.organization.department.entity.DepartmentEntity;
import com.pt.PerformanceTracker.organization.departmentDesignation.entity.DepartmentDesignationEntity;
import com.pt.PerformanceTracker.organization.designation.entity.DesignationEntity;
import com.pt.PerformanceTracker.organization.employee.entity.EmployeeEntity;
import com.pt.PerformanceTracker.organization.projects.entity.ProjectDepartmentEntity;
import com.pt.PerformanceTracker.organization.projects.entity.ProjectEntity;
import com.pt.PerformanceTracker.organization.user.entity.UserEntity;
import com.pt.PerformanceTracker.performance.kpa.entity.ProjectKpaEntity;
import com.pt.PerformanceTracker.performance.kpaEmployee.entity.ProjectKpaEmployeeEntity;
import com.pt.PerformanceTracker.performance.kra.entity.ProjectKraEntity;
import com.pt.PerformanceTracker.security.converter.KeycloakJwtRoleConverter;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Who sees which KRAs, KPAs and assignments, through the real HTTP, security and query layers.
 * Uses the dev database like the context test; everything it creates is rolled back.
 */
@SpringBootTest(properties = {"logging.level.org.springframework.security=INFO", "logging.level.org.hibernate.orm.jdbc.bind=OFF"})
@Transactional
class KraKpaVisibilityTest
{
    @Autowired
    private WebApplicationContext applicationContext;
    @Autowired
    private EntityManager entityManager;

    /** Prefix that separates this test's rows from existing dev data. */
    private final String tag = "T" + UUID.randomUUID().toString().substring(0, 8) + "-";
    private long nextCode = 987_650_000L;

    private MockMvc mvc;
    private ProjectEntity project;
    private DepartmentDesignationEntity ownDepartment;
    private DepartmentDesignationEntity otherDepartment;
    private EmployeeEntity employee;
    private EmployeeEntity colleague;
    private ProjectKraEntity unassignedKra;
    private ProjectKraEntity foreignKra;
    private ProjectKpaEntity ownKpa;
    private ProjectKpaEntity colleagueKpa;
    private ProjectKpaEmployeeEntity ownAssignment;

    @BeforeEach
    void setUp()
    {
        mvc = MockMvcBuilders.webAppContextSetup(applicationContext).apply(springSecurity()).build();

        ownDepartment = department("own");
        otherDepartment = department("other");
        project = save(ProjectEntity.builder().projectName(tag + "project").build());
        ProjectDepartmentEntity own = save(ProjectDepartmentEntity.builder().project(project).department(ownDepartment.getDepartment()).build());
        ProjectDepartmentEntity other = save(ProjectDepartmentEntity.builder().project(project).department(otherDepartment.getDepartment()).build());

        employee = user("employee", ownDepartment);
        colleague = user("colleague", ownDepartment);
        user("manager", ownDepartment);
        user("admin", otherDepartment);

        ProjectKraEntity sharedKra = kra("shared", own);
        unassignedKra = kra("unassigned", own);
        // Another department's KRA the employee is still assigned to (e.g. moved after assignment).
        ProjectKraEntity movedKra = kra("moved", other);
        foreignKra = kra("foreign", other);

        ownKpa = kpa("own", sharedKra);
        colleagueKpa = kpa("colleague", sharedKra);
        ProjectKpaEntity movedKpa = kpa("moved", movedKra);
        kpa("foreign", foreignKra);

        ownAssignment = assign(ownKpa, employee);
        assign(colleagueKpa, colleague);
        assign(movedKpa, employee);

        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void employeeSeesDepartmentKrasAndAssignedOnes() throws Exception
    {
        assertNames(getAs("employee", "EMPLOYEE", kras()), "kraName", "shared", "unassigned", "moved");
        getAs("employee", "EMPLOYEE", "/project-kras/" + unassignedKra.getId()).andExpect(status().isOk());
        getAs("employee", "EMPLOYEE", "/project-kras/" + foreignKra.getId()).andExpect(status().isForbidden());
    }

    @Test
    void employeeSeesOnlyOwnKpas() throws Exception
    {
        assertNames(getAs("employee", "EMPLOYEE", kpas()), "kpaName", "own", "moved");
        getAs("employee", "EMPLOYEE", "/project-kpas/" + colleagueKpa.getId()).andExpect(status().isForbidden());
    }

    @Test
    void employeeCannotUseEmployeeFilterToLookUpColleagues() throws Exception
    {
        String filter = "&employeeId=" + colleague.getId();

        assertNames(getAs("employee", "EMPLOYEE", kras() + filter), "kraName", "shared", "unassigned", "moved");
        assertNames(getAs("employee", "EMPLOYEE", kpas() + filter), "kpaName", "own", "moved");
        assertNames(getAs("employee", "EMPLOYEE", assignments() + filter), "projectKpaName", "own", "moved");
    }

    @Test
    void managerSeesAndFiltersOnlyOwnDepartment() throws Exception
    {
        assertNames(getAs("manager", "MANAGER", kras()), "kraName", "shared", "unassigned");
        assertNames(getAs("manager", "MANAGER", kpas()), "kpaName", "own", "colleague");
        assertNames(getAs("manager", "MANAGER", assignments()), "projectKpaName", "own", "colleague");

        // The employee is also assigned in the other department; that part stays hidden.
        String filter = "&employeeId=" + employee.getId();
        assertNames(getAs("manager", "MANAGER", kras() + filter), "kraName", "shared");
        assertNames(getAs("manager", "MANAGER", kpas() + filter), "kpaName", "own");

        getAs("manager", "MANAGER", kras() + "&departmentId=" + otherDepartment.getDepartment().getId()).andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "HR_ADMIN"})
    void adminsSeeAndFilterEverything(String role) throws Exception
    {
        assertNames(getAs("admin", role, kras()), "kraName", "shared", "unassigned", "moved", "foreign");
        assertNames(getAs("admin", role, kpas()), "kpaName", "own", "colleague", "moved", "foreign");

        String filter = "&employeeId=" + employee.getId();
        assertNames(getAs("admin", role, kras() + filter), "kraName", "shared", "moved");
        assertNames(getAs("admin", role, kpas() + filter), "kpaName", "own", "moved");
        assertNames(getAs("admin", role, kpas() + filter + "&departmentId=" + ownDepartment.getDepartment().getId()), "kpaName", "own");
    }

    @Test
    void responsesNameEmployeeKpaKraProjectAndDepartment() throws Exception
    {
        getAs("admin", "ADMIN", "/project-kpa-employees/" + ownAssignment.getId())
                .andExpect(jsonPath("$.projectKpaId").value(ownKpa.getId()))
                .andExpect(jsonPath("$.employeeId").value(employee.getId()))
                .andExpect(jsonPath("$.employeeCode").value(employee.getEmployeeCode()))
                .andExpect(jsonPath("$.employeeName").value("employee Test"))
                .andExpect(jsonPath("$.projectKpaName").value(tag + "own"))
                .andExpect(jsonPath("$.projectKraName").value(tag + "shared"))
                .andExpect(jsonPath("$.projectId").value(project.getId()))
                .andExpect(jsonPath("$.projectName").value(tag + "project"))
                .andExpect(jsonPath("$.departmentName").value(tag + "own"));

        getAs("admin", "ADMIN", "/project-kpas/" + ownKpa.getId())
                .andExpect(jsonPath("$.projectName").value(tag + "project"))
                .andExpect(jsonPath("$.departmentId").value(ownDepartment.getDepartment().getId()))
                .andExpect(jsonPath("$.departmentName").value(tag + "own"));
    }

    private String kras()
    {
        return "/project-kras?size=100&search=" + tag;
    }

    private String kpas()
    {
        return "/project-kpas?size=100&search=" + tag;
    }

    private String assignments()
    {
        return "/project-kpa-employees?size=100&projectId=" + project.getId();
    }

    private ResultActions getAs(String user, String role, String url) throws Exception
    {
        return mvc.perform(get(url).with(jwt()
                .jwt(token -> token.subject(tag + user)
                        .claim("resource_access", Map.of("performance-tracker", Map.of("roles", List.of(role)))))
                .authorities(new KeycloakJwtRoleConverter())));
    }

    private void assertNames(ResultActions result, String field, String... expected) throws Exception
    {
        Object[] names = java.util.Arrays.stream(expected).map(name -> tag + name).toArray();
        result.andExpect(status().isOk()).andExpect(jsonPath("$.content[*]." + field, containsInAnyOrder(names)));
    }

    private DepartmentDesignationEntity department(String name)
    {
        DepartmentEntity department = save(DepartmentEntity.builder().departmentCode(nextCode++).departmentName(tag + name).build());
        DesignationEntity designation = save(DesignationEntity.builder().designationName(tag + name).build());
        return save(DepartmentDesignationEntity.builder().department(department).designation(designation).build());
    }

    private EmployeeEntity user(String name, DepartmentDesignationEntity membership)
    {
        String email = tag + name + "@example.test";
        EmployeeEntity created = save(EmployeeEntity.builder().employeeCode(nextCode++).firstName(name).lastName("Test").email(email)
                .departmentDesignations(new HashSet<>(Set.of(membership))).build());
        save(UserEntity.builder().employee(created).firstName(name).keycloakId(tag + name).email(email).build());
        return created;
    }

    private ProjectKraEntity kra(String name, ProjectDepartmentEntity projectDepartment)
    {
        return save(ProjectKraEntity.builder().projectDepartment(projectDepartment).kraName(tag + name).build());
    }

    private ProjectKpaEntity kpa(String name, ProjectKraEntity kra)
    {
        ProjectKpaEntity kpa = new ProjectKpaEntity();
        kpa.setProjectKra(kra);
        kpa.setKpaName(tag + name);
        return save(kpa);
    }

    private ProjectKpaEmployeeEntity assign(ProjectKpaEntity kpa, EmployeeEntity assignee)
    {
        return save(ProjectKpaEmployeeEntity.builder().projectKpa(kpa).employee(assignee).build());
    }

    private <T> T save(T entity)
    {
        entityManager.persist(entity);
        return entity;
    }
}

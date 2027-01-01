package com.pt.PerformanceTracker;

import com.pt.PerformanceTracker.organization.department.entity.DepartmentEntity;
import com.pt.PerformanceTracker.organization.departmentDesignation.entity.DepartmentDesignationEntity;
import com.pt.PerformanceTracker.organization.designation.entity.DesignationEntity;
import com.pt.PerformanceTracker.organization.employee.entity.EmployeeEntity;
import com.pt.PerformanceTracker.organization.projects.entity.ProjectDepartmentEntity;
import com.pt.PerformanceTracker.organization.projects.entity.ProjectEntity;
import com.pt.PerformanceTracker.organization.user.entity.UserEntity;
import com.pt.PerformanceTracker.performance.kpa.entity.ProjectKpaEntity;
import com.pt.PerformanceTracker.performance.kpaEmployee.entity.ProjectKpaEmployeeEntity;
import com.pt.PerformanceTracker.performance.kpaTask.entity.ProjectKpaTaskEntity;
import com.pt.PerformanceTracker.performance.kpaTask.entity.TaskStatus;
import com.pt.PerformanceTracker.performance.kra.entity.ProjectKraEntity;
import com.pt.PerformanceTracker.security.converter.KeycloakJwtRoleConverter;
import com.pt.PerformanceTracker.security.keycloak.service.KeycloakUserService;
import com.pt.PerformanceTracker.security.role.entity.RoleEntity;
import jakarta.persistence.EntityManager;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.ProcessingException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItems;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Who may update and permanently delete what, through the real HTTP, security and database layers.
 * Uses the dev database; everything is rolled back. Keycloak is mocked, so no login is touched.
 */
@SpringBootTest(properties = {"logging.level.org.springframework.security=INFO", "logging.level.org.hibernate.orm.jdbc.bind=OFF",
        "logging.level.org.hibernate.SQL=OFF", "spring.jpa.show-sql=false"})
@Transactional
class UpdateDeleteAccessTest
{
    @Autowired
    private WebApplicationContext applicationContext;
    @Autowired
    private EntityManager entityManager;
    @MockitoBean
    private KeycloakUserService keycloakUserService;

    private final String tag = "T" + UUID.randomUUID().toString().substring(0, 8) + "-";
    private long nextCode = 987_650_000L;

    private MockMvc mvc;
    private DepartmentDesignationEntity own;
    private DepartmentDesignationEntity ownSecond;
    private DepartmentDesignationEntity other;
    private EmployeeEntity employee;
    private EmployeeEntity colleague;
    private EmployeeEntity manager;
    private EmployeeEntity stranger;
    private ProjectEntity project;
    private ProjectDepartmentEntity ownProjectDepartment;
    private ProjectKraEntity kra;
    private ProjectKraEntity otherKra;
    private ProjectKpaEntity kpa;
    private ProjectKpaEntity otherKpa;
    private ProjectKpaEmployeeEntity assignment;
    private ProjectKpaEmployeeEntity otherAssignment;
    private ProjectKpaTaskEntity task;
    private ProjectKpaTaskEntity otherTask;

    @BeforeEach
    void setUp()
    {
        mvc = MockMvcBuilders.webAppContextSetup(applicationContext).apply(springSecurity()).build();

        own = department("own");
        ownSecond = save(DepartmentDesignationEntity.builder().department(own.getDepartment())
                .designation(save(DesignationEntity.builder().designationName(tag + "second").build())).build());
        other = department("other");

        employee = user("employee", own);
        colleague = user("colleague", own);
        manager = user("manager", own);
        user("admin", other);
        stranger = user("stranger", other);

        project = save(ProjectEntity.builder().projectName(tag + "project").build());
        ownProjectDepartment = save(ProjectDepartmentEntity.builder().project(project).department(own.getDepartment()).build());
        ProjectDepartmentEntity otherProjectDepartment = save(ProjectDepartmentEntity.builder().project(project).department(other.getDepartment()).build());
        kra = save(ProjectKraEntity.builder().projectDepartment(ownProjectDepartment).kraName(tag + "kra").build());
        otherKra = save(ProjectKraEntity.builder().projectDepartment(otherProjectDepartment).kraName(tag + "otherKra").build());
        kpa = kpa("kpa", kra);
        otherKpa = kpa("otherKpa", otherKra);
        assignment = save(ProjectKpaEmployeeEntity.builder().projectKpa(kpa).employee(employee).build());
        otherAssignment = save(ProjectKpaEmployeeEntity.builder().projectKpa(otherKpa).employee(stranger).build());
        task = save(ProjectKpaTaskEntity.builder().kpaEmployeeAssignment(assignment).taskName(tag + "task").build());
        otherTask = save(ProjectKpaTaskEntity.builder().kpaEmployeeAssignment(otherAssignment).taskName(tag + "otherTask").build());

        entityManager.flush();
        entityManager.clear();
    }

    // ----- employee: personal details only -----

    @Test
    void employeeUpdatesOnlyTheirPersonalDetails() throws Exception
    {
        patchAs("employee", "EMPLOYEE", "/employees/me",
                "{\"firstName\":\" New \",\"lastName\":\"\",\"phone\":\"+919876543210\",\"email\":\"x@y.z\",\"id\":1,\"departmentDesignationIds\":[" + other.getId() + "]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(employee.getId()))
                .andExpect(jsonPath("$.data.firstName").value("New"))
                .andExpect(jsonPath("$.data.phone").value("+919876543210"))
                .andExpect(jsonPath("$.data.email").value(tag + "employee@example.test"))
                .andExpect(jsonPath("$.data.department.id").value(own.getDepartment().getId()));

        entityManager.flush();
        entityManager.clear();
        UserEntity account = userOf(employee);
        assertThat(account.getFirstName()).isEqualTo("New");
        assertThat(account.getLastName()).isEmpty();

        // Only the sent field changes.
        patchAs("employee", "EMPLOYEE", "/employees/me", "{\"phone\":\"\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.firstName").value("New"));
        getAs("employee", "EMPLOYEE", "/employees/me").andExpect(jsonPath("$.data.phone").isEmpty());
        patchAs("employee", "EMPLOYEE", "/employees/me", "{\"firstName\":\"  \"}").andExpect(status().isBadRequest());
    }

    @Test
    void employeeCanUpdateNothingElse() throws Exception
    {
        for (String url : updateUrls())
        {
            patchAs("employee", "EMPLOYEE", url, "{}").andExpect(status().isForbidden());
        }
        patchAs("employee", "EMPLOYEE", "/employees/update/" + employee.getId(), "{\"firstName\":\"X\"}").andExpect(status().isForbidden());

        // Existing flow: the status of their own task, never someone else's.
        patchAs("employee", "EMPLOYEE", "/project-kpa-tasks/update/" + task.getId(), "{\"status\":\"COMPLETED\"}").andExpect(status().isOk());
        patchAs("employee", "EMPLOYEE", "/project-kpa-tasks/update/" + otherTask.getId(), "{\"status\":\"COMPLETED\"}").andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @ValueSource(strings = {"EMPLOYEE", "MANAGER"})
    void onlyAdminsMayDelete(String role) throws Exception
    {
        for (String url : deleteUrls())
        {
            sendAs(role.toLowerCase(), role, HttpMethod.DELETE, url, null).andExpect(status().isForbidden());
        }
        verifyNoInteractions(keycloakUserService);
    }

    // ----- manager: own department only -----

    @Test
    void managerUpdatesOwnDepartmentButNoOther() throws Exception
    {
        String body = "{\"description\":\"changed\"}";
        patchAs("manager", "MANAGER", "/departments/update/" + own.getDepartment().getId(), body).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.description").value("changed"))
                .andExpect(jsonPath("$.data.departmentName").value(tag + "own"));
        patchAs("manager", "MANAGER", "/departments/update/" + other.getDepartment().getId(), body).andExpect(status().isForbidden());
        sendAs("manager", "MANAGER", HttpMethod.PUT, "/departments/update/" + other.getDepartment().getId(), "{\"departmentName\":\"X\"}").andExpect(status().isForbidden());

        patchAs("manager", "MANAGER", "/project-kras/update/" + kra.getId(), body).andExpect(status().isOk());
        patchAs("manager", "MANAGER", "/project-kras/update/" + otherKra.getId(), body).andExpect(status().isForbidden());
        patchAs("manager", "MANAGER", "/project-kpas/update/" + kpa.getId(), body).andExpect(status().isOk());
        patchAs("manager", "MANAGER", "/project-kpas/update/" + otherKpa.getId(), body).andExpect(status().isForbidden());
        patchAs("manager", "MANAGER", "/project-kpa-tasks/update/" + task.getId(), body).andExpect(status().isOk());
        patchAs("manager", "MANAGER", "/project-kpa-tasks/update/" + otherTask.getId(), body).andExpect(status().isForbidden());
        patchAs("manager", "MANAGER", "/project-kpa-employees/update/" + otherAssignment.getId(), "{}").andExpect(status().isForbidden());

        // Shared by all departments, so admins only.
        patchAs("manager", "MANAGER", "/projects/update/" + project.getId(), body).andExpect(status().isForbidden());
        patchAs("manager", "MANAGER", "/designations/update/" + own.getDesignation().getId(), body).andExpect(status().isForbidden());
        patchAs("manager", "MANAGER", "/project-departments/update/" + ownProjectDepartment.getId(), "{}").andExpect(status().isForbidden());
        patchAs("manager", "MANAGER", "/users/update/" + userOf(employee).getId(), "{}").andExpect(status().isForbidden());
    }

    @Test
    void managerUpdatesEmployeesOfOwnDepartmentOnly() throws Exception
    {
        String url = "/employees/update/";
        patchAs("manager", "MANAGER", url + employee.getId(), "{\"firstName\":\"Changed\",\"departmentDesignationIds\":[" + ownSecond.getId() + "]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.firstName").value("Changed"))
                .andExpect(jsonPath("$.data.lastName").value("Test"));

        patchAs("manager", "MANAGER", url + stranger.getId(), "{\"firstName\":\"X\"}").andExpect(status().isForbidden());
        // Not by moving someone out of, or taking someone into, the department either.
        patchAs("manager", "MANAGER", url + employee.getId(), "{\"departmentDesignationIds\":[" + other.getId() + "]}").andExpect(status().isForbidden());
        patchAs("manager", "MANAGER", url + stranger.getId(), "{\"departmentDesignationIds\":[" + own.getId() + "]}").andExpect(status().isForbidden());
        sendAs("manager", "MANAGER", HttpMethod.PUT, url + stranger.getId(),
                "{\"firstName\":\"X\",\"lastName\":\"Y\",\"departmentDesignationIds\":[" + own.getId() + "]}").andExpect(status().isForbidden());
    }

    @Test
    void managerCannotChangeTheirOwnDesignation() throws Exception
    {
        String url = "/employees/update/" + manager.getId();
        patchAs("manager", "MANAGER", url, "{\"firstName\":\"Boss\"}").andExpect(status().isOk());
        patchAs("manager", "MANAGER", url, "{\"departmentDesignationIds\":[" + ownSecond.getId() + "]}").andExpect(status().isForbidden());
        patchAs("manager", "MANAGER", url, "{\"joiningDate\":\"2001-01-01\"}").andExpect(status().isForbidden());
        patchAs("manager", "MANAGER", "/employees/me", "{\"phone\":\"9876543210\"}").andExpect(status().isOk());
    }

    // ----- admins: everything -----

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "HR_ADMIN"})
    void adminsDeleteFromTheDatabaseOnceNothingDependsOnIt(String role) throws Exception
    {
        Long employeeAccount = userOf(employee).getId();

        // From the bottom up; each parent is refused until its children are gone.
        refused(role, "/project-kpa-employees/delete/" + assignment.getId(), "tasks: 1");
        deleted(role, "/project-kpa-tasks/delete/" + task.getId(), ProjectKpaTaskEntity.class, task.getId());
        refused(role, "/project-kpas/delete/" + kpa.getId(), "assigned employees: 1, tasks: 0");
        refused(role, "/employees/delete/" + employee.getId(), "KPA assignments: 1, user accounts: 1");
        deleted(role, "/project-kpa-employees/delete/" + assignment.getId(), ProjectKpaEmployeeEntity.class, assignment.getId());
        refused(role, "/project-kras/delete/" + kra.getId(), "KPAs: 1");
        deleted(role, "/project-kpas/delete/" + kpa.getId(), ProjectKpaEntity.class, kpa.getId());
        refused(role, "/project-departments/delete/" + ownProjectDepartment.getId(), "KRAs: 1");
        deleted(role, "/project-kras/delete/" + kra.getId(), ProjectKraEntity.class, kra.getId());
        refused(role, "/projects/delete/" + project.getId(), "departments: 2");
        deleted(role, "/project-departments/delete/" + ownProjectDepartment.getId(), ProjectDepartmentEntity.class, ownProjectDepartment.getId());

        deleted(role, "/users/delete/" + employeeAccount, UserEntity.class, employeeAccount);
        verify(keycloakUserService).updateUserEnabled(tag + "employee", false);
        deleted(role, "/employees/delete/" + employee.getId(), EmployeeEntity.class, employee.getId());

        refused(role, "/department-designations/delete/" + own.getId(), "employees: 2");
        refused(role, "/designations/delete/" + own.getDesignation().getId(), "departments: 1");
        refused(role, "/departments/delete/" + own.getDepartment().getId(), "designations: 2, employees: 2");
        for (EmployeeEntity remaining : List.of(colleague, manager))
        {
            deleted(role, "/users/delete/" + userOf(remaining).getId(), EmployeeEntity.class, -1L);
            deleted(role, "/employees/delete/" + remaining.getId(), EmployeeEntity.class, remaining.getId());
        }
        deleted(role, "/department-designations/delete/" + own.getId(), DepartmentDesignationEntity.class, own.getId());
        deleted(role, "/department-designations/delete/" + ownSecond.getId(), DepartmentDesignationEntity.class, ownSecond.getId());
        deleted(role, "/designations/delete/" + own.getDesignation().getId(), DesignationEntity.class, own.getDesignation().getId());
        deleted(role, "/departments/delete/" + own.getDepartment().getId(), DepartmentEntity.class, own.getDepartment().getId());
    }

    @Test
    void deletingAnUnusedProjectWorksAndMissingRecordsAre404() throws Exception
    {
        ProjectEntity unused = save(ProjectEntity.builder().projectName(tag + "unused").build());
        deleted("ADMIN", "/projects/delete/" + unused.getId(), ProjectEntity.class, unused.getId());

        for (String url : deleteUrls())
        {
            sendAs("admin", "ADMIN", HttpMethod.DELETE, url.replaceAll("\\d+$", "999999999"), null).andExpect(status().isNotFound());
        }
    }

    @Test
    void kpaCanBeDeletedOnceEveryoneIsUnassignedAndNoTasksRemain() throws Exception
    {
        ProjectKpaEmployeeEntity second = save(ProjectKpaEmployeeEntity.builder()
                .projectKpa(entityManager.getReference(ProjectKpaEntity.class, kpa.getId()))
                .employee(entityManager.getReference(EmployeeEntity.class, colleague.getId())).build());
        String url = "/project-kpas/delete/" + kpa.getId();
        refused("ADMIN", url, "assigned employees: 2, tasks: 1");

        // One person unassigned, one still assigned: nothing may be removed.
        patchAs("admin", "ADMIN", "/project-kpa-employees/deactivate/" + assignment.getId(), "{}").andExpect(status().is2xxSuccessful());
        refused("ADMIN", url, "assigned employees: 1, tasks: 1");
        patchAs("admin", "ADMIN", "/project-kpa-employees/deactivate/" + second.getId(), "{}").andExpect(status().is2xxSuccessful());

        // Tasks are work history, also when inactive.
        patchAs("admin", "ADMIN", "/project-kpa-tasks/deactivate/" + task.getId(), "{}");
        refused("ADMIN", url, "assigned employees: 0, tasks: 1");
        entityManager.clear();
        assertThat(entityManager.find(ProjectKpaEmployeeEntity.class, assignment.getId())).isNotNull();
        assertThat(entityManager.find(ProjectKpaEmployeeEntity.class, second.getId())).isNotNull();

        entityManager.createQuery("delete from ProjectKpaTaskEntity t where t.id = :id").setParameter("id", task.getId()).executeUpdate();
        deleted("ADMIN", url, ProjectKpaEntity.class, kpa.getId());
        assertThat(entityManager.find(ProjectKpaEmployeeEntity.class, assignment.getId())).isNull();
        assertThat(entityManager.find(ProjectKpaEmployeeEntity.class, second.getId())).isNull();

        // Other KPAs and the people are untouched.
        assertThat(entityManager.find(ProjectKpaEmployeeEntity.class, otherAssignment.getId())).isNotNull();
        assertThat(entityManager.find(EmployeeEntity.class, employee.getId())).isNotNull();
    }

    @Test
    void deletingATaskRecalculatesCompletion() throws Exception
    {
        ProjectKpaTaskEntity done = save(ProjectKpaTaskEntity.builder().kpaEmployeeAssignment(entityManager.getReference(ProjectKpaEmployeeEntity.class, assignment.getId()))
                .taskName(tag + "done").status(TaskStatus.COMPLETED).build());

        sendAs("admin", "ADMIN", HttpMethod.DELETE, "/project-kpa-tasks/delete/" + task.getId(), null).andExpect(status().isNoContent());
        getAs("admin", "ADMIN", "/project-kpa-employees/" + assignment.getId()).andExpect(jsonPath("$.completionPercentage").value(100.0));
        sendAs("admin", "ADMIN", HttpMethod.DELETE, "/project-kpa-tasks/delete/" + done.getId(), null).andExpect(status().isNoContent());
        getAs("admin", "ADMIN", "/project-kpa-employees/" + assignment.getId()).andExpect(jsonPath("$.completionPercentage").value(0));
    }

    @Test
    void adminsPatchOnlyTheSentFields() throws Exception
    {
        patchAs("admin", "ADMIN", "/designations/update/" + own.getDesignation().getId(), "{\"description\":\"d\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.designationName").value(tag + "own")).andExpect(jsonPath("$.data.description").value("d"));
        patchAs("admin", "ADMIN", "/employees/update/" + stranger.getId(), "{\"joiningDate\":\"2024-05-01\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.joiningDate").value("2024-05-01")).andExpect(jsonPath("$.data.firstName").value("stranger"));
        patchAs("admin", "ADMIN", "/departments/update/" + own.getDepartment().getId(), "{\"departmentName\":\" \"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.departmentName").exists());
        patchAs("admin", "ADMIN", "/departments/update/" + own.getDepartment().getId(), "{\"departmentName\":\"" + tag + "other\"}").andExpect(status().isConflict());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void projectAndKpaNamesCannotBeBlank(String blank) throws Exception
    {
        String projectUrl = "/projects/update/" + project.getId();
        String kpaUrl = "/project-kpas/update/" + kpa.getId();
        patchAs("admin", "ADMIN", projectUrl, "{\"projectName\":\"" + blank + "\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.projectName").value("Project name cannot be blank."));
        patchAs("admin", "ADMIN", kpaUrl, "{\"kpaName\":\"" + blank + "\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.kpaName").value("KPA name cannot be blank."));

        // Leaving the name out still updates the rest and keeps the name.
        patchAs("admin", "ADMIN", projectUrl, "{\"description\":\"d\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.projectName").value(tag + "project")).andExpect(jsonPath("$.description").value("d"));
        patchAs("admin", "ADMIN", kpaUrl, "{\"kpaName\":\" " + tag + "renamed \"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.kpaName").value(tag + "renamed"));
    }

    @Test
    void linksCanOnlyChangeWhileUnused() throws Exception
    {
        String toOther = "{\"departmentId\":" + other.getDepartment().getId() + "}";
        patchAs("admin", "ADMIN", "/department-designations/update/" + own.getId(), toOther).andExpect(status().isConflict());
        patchAs("manager", "MANAGER", "/department-designations/update/" + ownSecond.getId(), toOther).andExpect(status().isForbidden());
        patchAs("admin", "ADMIN", "/department-designations/update/" + ownSecond.getId(), toOther).andExpect(status().isOk());

        ProjectEntity second = save(ProjectEntity.builder().projectName(tag + "second").build());
        String toSecond = "{\"projectId\":" + second.getId() + "}";
        patchAs("admin", "ADMIN", "/project-departments/update/" + ownProjectDepartment.getId(), toSecond).andExpect(status().isConflict());

        String toColleague = "{\"employeeId\":" + colleague.getId() + "}";
        String url = "/project-kpa-employees/update/" + assignment.getId();
        patchAs("manager", "MANAGER", url, toColleague).andExpect(status().isConflict());
        sendAs("admin", "ADMIN", HttpMethod.DELETE, "/project-kpa-tasks/delete/" + task.getId(), null).andExpect(status().isNoContent());
        patchAs("manager", "MANAGER", url, "{\"employeeId\":" + stranger.getId() + "}").andExpect(status().isBadRequest());
        patchAs("manager", "MANAGER", url, toColleague).andExpect(status().isOk()).andExpect(jsonPath("$.employeeId").value(colleague.getId()));
    }

    // ----- user accounts and Keycloak -----

    @Test
    void userPatchTouchesOnlyWhatWasSent() throws Exception
    {
        patchAs("admin", "ADMIN", "/users/update/" + userOf(employee).getId(), "{\"enabled\":false}").andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));
        verify(keycloakUserService).updateUserEnabled(tag + "employee", false);
        verify(keycloakUserService, never()).updateUserRoles(anyString(), any());

        getAs("admin", "ADMIN", "/users/roles").andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4)).andExpect(jsonPath("$[*].name", hasItems("ADMIN", "HR_ADMIN", "MANAGER", "EMPLOYEE")));
    }

    @Test
    void ownAccountCannotBeDeleted() throws Exception
    {
        Long self = entityManager.createQuery("select u.id from UserEntity u where u.keycloakId = :id", Long.class).setParameter("id", tag + "admin").getSingleResult();
        sendAs("admin", "ADMIN", HttpMethod.DELETE, "/users/delete/" + self, null).andExpect(status().isBadRequest());
        verify(keycloakUserService, never()).updateUserEnabled(anyString(), anyBoolean());
    }

    /** The token of a deleted admin stays valid for some minutes and still carries the ADMIN role. */
    @Test
    void deletedAdminLosesAccessAtOnce() throws Exception
    {
        RoleEntity adminRole = entityManager.createQuery("select r from RoleEntity r where r.name = 'ADMIN'", RoleEntity.class).getSingleResult();
        entityManager.createQuery("select u from UserEntity u where u.keycloakId = :id", UserEntity.class).setParameter("id", tag + "admin").getSingleResult().getRoles().add(adminRole);

        getAs("colleague", "ADMIN", "/users").andExpect(status().isOk());
        sendAs("admin", "ADMIN", HttpMethod.DELETE, "/users/delete/" + userOf(colleague).getId(), null).andExpect(status().isNoContent());

        for (String url : List.of("/users", "/users/roles", "/keycloak/users", "/employees/me"))
        {
            getAs("colleague", "ADMIN", url).andExpect(status().isForbidden()).andExpect(jsonPath("$.message", containsString("not linked")));
        }
        getAs("admin", "ADMIN", "/users").andExpect(status().isOk());
    }

    @Test
    void keycloakProblemsAreReportedClearly() throws Exception
    {
        doThrow(new NotFoundException()).when(keycloakUserService).updateUserEnabled(tag + "employee", false);
        sendAs("admin", "ADMIN", HttpMethod.DELETE, "/users/delete/" + userOf(employee).getId(), null).andExpect(status().isNoContent());

        doThrow(new ProcessingException("down")).when(keycloakUserService).updateUserEnabled(tag + "colleague", false);
        sendAs("admin", "ADMIN", HttpMethod.DELETE, "/users/delete/" + userOf(colleague).getId(), null).andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.errorCode").value("KEYCLOAK-001"));
    }

    // ----- errors, CORS, Swagger -----

    @Test
    void unknownSortFieldIsABadRequest() throws Exception
    {
        getAs("admin", "ADMIN", "/employees?sort=nope").andExpect(status().isBadRequest());
        getAs("admin", "ADMIN", "/designations?sort=nope").andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {"PATCH", "DELETE", "PUT"})
    void browsersMayCallTheWriteApis(String method) throws Exception
    {
        String origin = "http://localhost:3000";
        mvc.perform(options("/departments/delete/1").header("Origin", origin).header("Access-Control-Request-Method", method)
                        .header("Access-Control-Request-Headers", "authorization,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", origin))
                .andExpect(header().string("Access-Control-Allow-Methods", containsString(method)));

        // Errors carry the header too; otherwise the browser reports a CORS error instead of the real one.
        mvc.perform(request(HttpMethod.valueOf(method), "/departments/delete/1").header("Origin", origin))
                .andExpect(status().isUnauthorized()).andExpect(header().string("Access-Control-Allow-Origin", origin));
    }

    @Test
    void swaggerOpensInDevAndListsRoles() throws Exception
    {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.paths['/project-kras/delete/{id}'].delete.description", containsString("Roles: ADMIN, HR_ADMIN")))
                .andExpect(jsonPath("$.paths['/project-kras/delete/{id}'].delete.responses['204']").exists())
                .andExpect(jsonPath("$.paths['/project-kras/create'].post.responses['201']").exists())
                .andExpect(jsonPath("$.paths['/project-kras'].get.parameters[*].name", hasItems("page", "size", "sort")));
        mvc.perform(get("/departments")).andExpect(status().isUnauthorized());
    }

    // ----- helpers -----

    private List<String> updateUrls()
    {
        return List.of("/departments/update/" + own.getDepartment().getId(), "/designations/update/" + own.getDesignation().getId(),
                "/department-designations/update/" + own.getId(), "/employees/update/" + colleague.getId(), "/users/update/" + userOf(employee).getId(),
                "/projects/update/" + project.getId(), "/project-departments/update/" + ownProjectDepartment.getId(), "/project-kras/update/" + kra.getId(),
                "/project-kpas/update/" + kpa.getId(), "/project-kpa-employees/update/" + assignment.getId());
    }

    private List<String> deleteUrls()
    {
        return List.of("/departments/delete/" + own.getDepartment().getId(), "/designations/delete/" + own.getDesignation().getId(),
                "/department-designations/delete/" + own.getId(), "/employees/delete/" + employee.getId(), "/users/delete/" + userOf(employee).getId(),
                "/projects/delete/" + project.getId(), "/project-departments/delete/" + ownProjectDepartment.getId(), "/project-kras/delete/" + kra.getId(),
                "/project-kpas/delete/" + kpa.getId(), "/project-kpa-employees/delete/" + assignment.getId(), "/project-kpa-tasks/delete/" + task.getId());
    }

    private void refused(String role, String url, String reason) throws Exception
    {
        sendAs("admin", role, HttpMethod.DELETE, url, null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("GEN-003")).andExpect(jsonPath("$.message", containsString(reason)));
    }

    private void deleted(String role, String url, Class<?> type, Long id) throws Exception
    {
        sendAs("admin", role, HttpMethod.DELETE, url, null).andExpect(status().isNoContent());
        entityManager.clear();
        assertThat(entityManager.find(type, id)).isNull();
    }

    private ResultActions patchAs(String user, String role, String url, String body) throws Exception
    {
        return sendAs(user, role, HttpMethod.PATCH, url, body);
    }

    private ResultActions getAs(String user, String role, String url) throws Exception
    {
        return sendAs(user, role, HttpMethod.GET, url, null);
    }

    private ResultActions sendAs(String user, String role, HttpMethod method, String url, String body) throws Exception
    {
        entityManager.flush();
        entityManager.clear();
        var call = request(method, url).with(jwt()
                .jwt(token -> token.subject(tag + user)
                        .claim("resource_access", Map.of("performance-tracker", Map.of("roles", List.of(role)))))
                .authorities(new KeycloakJwtRoleConverter()));
        return mvc.perform(body == null ? call : call.contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private UserEntity userOf(EmployeeEntity owner)
    {
        return entityManager.createQuery("select u from UserEntity u where u.employee.id = :id", UserEntity.class).setParameter("id", owner.getId()).getSingleResult();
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

    private ProjectKpaEntity kpa(String name, ProjectKraEntity parent)
    {
        ProjectKpaEntity created = new ProjectKpaEntity();
        created.setProjectKra(parent);
        created.setKpaName(tag + name);
        return save(created);
    }

    private <T> T save(T entity)
    {
        entityManager.persist(entity);
        return entity;
    }
}

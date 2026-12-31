package com.pt.PerformanceTracker.organization.employee;

import com.pt.PerformanceTracker.organization.employee.dto.requestDto.UpdateEmployeeRequestDto;
import com.pt.PerformanceTracker.organization.employee.entity.EmployeeEntity;
import com.pt.PerformanceTracker.organization.employee.mapper.EmployeeMapper;
import com.pt.PerformanceTracker.organization.user.entity.UserEntity;
import com.pt.PerformanceTracker.organization.user.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Employees can change their own phone and nothing else. Runs against the DEV database; every test rolls back.
 * Not part of a normal "mvn test": run with mvn test -Dtest=EmployeePhoneIT
 */
@SpringBootTest(properties = "spring.profiles.active=dev")
@Transactional
class EmployeePhoneIT {

    @Autowired private WebApplicationContext context;
    @Autowired private UserRepository userRepository;
    @Autowired private EmployeeMapper employeeMapper;
    @Autowired private EntityManager entityManager;

    private MockMvc mvc;
    private UserEntity user;
    private EmployeeEntity employee;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        user = userRepository.findAll().stream()
                .filter(u -> Boolean.TRUE.equals(u.getEnabled()) && Boolean.TRUE.equals(u.getEmployee().getActive()))
                .findFirst().orElseThrow();
        employee = user.getEmployee();
    }

    @Test
    void changesOnlyThePhone() throws Exception {
        String firstName = employee.getFirstName();
        String email = employee.getEmail();

        patchPhone("{\"phone\":\"+919876543210\",\"firstName\":\"Hacked\",\"email\":\"x@y.z\",\"id\":-1}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(employee.getId()))
                .andExpect(jsonPath("$.data.phone").value("+919876543210"));

        reload();
        assertThat(employee.getPhone()).isEqualTo("+919876543210");
        assertThat(employee.getFirstName()).isEqualTo(firstName);
        assertThat(employee.getEmail()).isEqualTo(email);
    }

    @Test
    void emptyPhoneClearsIt() throws Exception {
        employee.setPhone("9876543210");

        patchPhone("{\"phone\":\"\"}").andExpect(status().isOk());

        reload();
        assertThat(employee.getPhone()).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"phone\":null}", "{\"phone\":\"abc\"}", "{\"phone\":\"123\"}", "{\"phone\":\"1234567890123456\"}"})
    void rejectsInvalidPhone(String body) throws Exception {
        patchPhone(body).andExpect(status().isBadRequest());
    }

    @Test
    void employeeStillCannotUseTheHrUpdate() throws Exception {
        mvc.perform(put("/employees/update/" + employee.getId())
                        .with(jwt().jwt(j -> j.subject(user.getKeycloakId())).authorities(new SimpleGrantedAuthority("ROLE_EMPLOYEE")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"A\",\"lastName\":\"B\",\"departmentDesignationIds\":[1]}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void loginIsRequired() throws Exception {
        mvc.perform(patch("/employees/me/phone").contentType(MediaType.APPLICATION_JSON).content("{\"phone\":\"9876543210\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void hrUpdateWithoutPhoneKeepsTheStoredNumber() {
        EmployeeEntity target = EmployeeEntity.builder().phone("9876543210").build();
        UpdateEmployeeRequestDto request = new UpdateEmployeeRequestDto();

        employeeMapper.updateEmployeeFromRequest(request, target);
        assertThat(target.getPhone()).isEqualTo("9876543210");

        request.setPhone("");
        employeeMapper.updateEmployeeFromRequest(request, target);
        assertThat(target.getPhone()).isNull();
    }

    private ResultActions patchPhone(String body) throws Exception {
        return mvc.perform(patch("/employees/me/phone")
                .with(jwt().jwt(j -> j.subject(user.getKeycloakId())).authorities(new SimpleGrantedAuthority("ROLE_EMPLOYEE")))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private void reload() {
        entityManager.flush();
        entityManager.refresh(employee);
    }
}

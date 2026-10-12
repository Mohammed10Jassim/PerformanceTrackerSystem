package com.pt.PerformanceTracker.security.role.initializer;

import com.pt.PerformanceTracker.security.role.entity.RoleEntity;
import com.pt.PerformanceTracker.security.role.repository.RoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RoleDataInitializer implements CommandLineRunner {

    private final RoleRepository roleRepository;

    @Override
    public void run(String... args)
    {

        createRole("ADMIN");
        createRole("HR_ADMIN");
        createRole("MANAGER");
        createRole("EMPLOYEE");
    }




    private void createRole(String roleName) {

        if (!roleRepository.existsByNameIgnoreCase(roleName))
        {
            RoleEntity role = RoleEntity.builder().name(roleName).build();
            roleRepository.save(role);
        }
    }
}
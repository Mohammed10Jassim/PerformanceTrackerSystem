package com.pt.PerformanceTracker.organization.user.serviceImpl;

import com.pt.PerformanceTracker.common.exception.ResourceNotFoundException;
import com.pt.PerformanceTracker.common.exception.code.ErrorCode;
import com.pt.PerformanceTracker.organization.user.dto.requestDto.UpdateUserRequestDto;
import com.pt.PerformanceTracker.organization.user.dto.responseDto.UserResponseDto;
import com.pt.PerformanceTracker.organization.user.entity.UserEntity;
import com.pt.PerformanceTracker.organization.user.mapper.UserMapper;
import com.pt.PerformanceTracker.organization.user.repository.UserRepository;
import com.pt.PerformanceTracker.organization.user.service.UserService;
import com.pt.PerformanceTracker.security.keycloak.service.KeycloakUserService;
import com.pt.PerformanceTracker.security.role.entity.RoleEntity;
import com.pt.PerformanceTracker.security.role.repository.RoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserMapper userMapper;
    private final KeycloakUserService keycloakUserService;

    @Override
    @Transactional(readOnly = true)
    public UserResponseDto getUserById(Long userId) {

        UserEntity user = findUser(userId);
        return userMapper.toResponse(user);
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponseDto getUserByEmployeeId(Long employeeId)
    {

        UserEntity user = userRepository.findByEmployeeId(employeeId).orElseThrow(() -> new ResourceNotFoundException(ErrorCode.USER_NOT_FOUND, "User", "employeeId", employeeId));
        return userMapper.toResponse(user);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserResponseDto> getAllUsers(boolean activeOnly)
    {

        List<UserEntity> users = activeOnly ? userRepository.findAllByEnabledTrue() : userRepository.findAll();
        return users.stream().map(userMapper::toResponse).toList();
    }

    @Override
    public UserResponseDto updateUser(Long userId, UpdateUserRequestDto request)
    {

        UserEntity user = findUser(userId);

        Set<RoleEntity> roles = getRoles(request.getRoleIds());

        Set<String> roleNames = roles.stream().map(RoleEntity::getName).collect(Collectors.toSet());

        user.setEnabled(request.getEnabled());

        user.setRoles(roles);

        /*
         * Write and flush the PMS change first. If Keycloak then fails, the
         * exception rolls this transaction back, so the two systems never end
         * up out of sync with Keycloak updated and the database not.
         */
        UserEntity savedUser = userRepository.saveAndFlush(user);

        keycloakUserService.updateUser(user.getKeycloakId(), roleNames, request.getEnabled());

        return userMapper.toResponse(savedUser);
    }

    @Override
    public UserResponseDto activateUser(Long userId) {

        UserEntity user = findUser(userId);

        user.setEnabled(true);

        UserEntity savedUser = userRepository.saveAndFlush(user);

        keycloakUserService.updateUserEnabled(user.getKeycloakId(), true);

        return userMapper.toResponse(savedUser);
    }

    @Override
    public UserResponseDto deactivateUser(Long userId)
    {

        UserEntity user = findUser(userId);

        user.setEnabled(false);

        UserEntity savedUser = userRepository.saveAndFlush(user);

        keycloakUserService.updateUserEnabled(user.getKeycloakId(), false);

        return userMapper.toResponse(savedUser);
    }

    private Set<RoleEntity> getRoles(Set<Long> roleIds)
    {

        List<RoleEntity> roles = roleRepository.findAllById(roleIds);

        if (roles.size() != roleIds.size()) {

            throw new ResourceNotFoundException(ErrorCode.ROLE_NOT_FOUND, "Role", "ids", roleIds);
        }

        return new HashSet<>(roles);
    }

    private UserEntity findUser(Long userId)
    {
        return userRepository.findById(userId).orElseThrow(() -> new ResourceNotFoundException(ErrorCode.USER_NOT_FOUND, "User", "id", userId));
    }
}
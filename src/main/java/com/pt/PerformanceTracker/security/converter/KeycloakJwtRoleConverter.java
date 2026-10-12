package com.pt.PerformanceTracker.security.converter;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class KeycloakJwtRoleConverter implements Converter<Jwt, Collection<GrantedAuthority>>
{

    private static final String CLIENT_ID = "performance-tracker";
    @Override
    public Collection<GrantedAuthority> convert(Jwt source)
    {
        Map<?,?> resourceAccess = source.getClaim("resource_access");

        if(resourceAccess == null) return Collections.emptyList();

        Object clientAccess = resourceAccess.get(CLIENT_ID);

        if(!(clientAccess instanceof Map<?,?> clientRoles))
        {
            return Collections.emptyList();
        }
        Object rolesObject = clientRoles.get("roles");

        if(!(rolesObject instanceof List<?> roles)) return Collections.emptyList();

        return roles.stream()
                .map(Object::toString)
                .map(role-> new SimpleGrantedAuthority("ROLE_"+role))
                .collect(Collectors.toList());
    }
}
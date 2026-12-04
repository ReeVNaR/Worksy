package com.worksy.modules.auth.security;

import com.worksy.modules.organization.entity.Employee;
import com.worksy.modules.organization.entity.EmployeeStatus;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/**
 * Spring Security {@link UserDetails} backed by Worksy's {@link Employee} and {@code Role}.
 */
@Getter
public class EmployeeUserDetails implements UserDetails {

    private final Long id;
    private final String email;
    private final String passwordHash;
    private final EmployeeStatus status;
    private final String roleName;
    private final List<GrantedAuthority> authorities;

    public EmployeeUserDetails(Employee employee) {
        this.id = employee.getId();
        this.email = employee.getEmail();
        this.passwordHash = employee.getPasswordHash() != null ? employee.getPasswordHash() : "";
        this.status = employee.getStatus();
        this.roleName = employee.getRole().getName();
        String authority = normalizeRoleAuthority(this.roleName);
        this.authorities = List.of(new SimpleGrantedAuthority(authority));
    }

    private static String normalizeRoleAuthority(String rawRoleName) {
        String upper = rawRoleName.trim().toUpperCase();
        return upper.startsWith("ROLE_") ? upper : "ROLE_" + upper;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return status != EmployeeStatus.TERMINATED;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return status == EmployeeStatus.ACTIVE || status == EmployeeStatus.ON_LEAVE;
    }
}

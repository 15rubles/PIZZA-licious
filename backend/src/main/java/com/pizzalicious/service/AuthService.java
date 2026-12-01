package com.pizzalicious.service;

import com.pizzalicious.model.entity.UserEntity;
import com.pizzalicious.model.entity.UserEntity.Role;
import com.pizzalicious.repository.UserRepository;
import com.pizzalicious.view.AuthDtos;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.Serial;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final SecurityContextHolderStrategy contextHolder = SecurityContextHolder.getContextHolderStrategy();
    private final SecurityContextRepository contextRepository = new HttpSessionSecurityContextRepository();

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
    }

    @Transactional
    public UserEntity registerCustomer(AuthDtos.RegisterRequest request) {
        String email = normalize(request.email());
        if (users.existsByEmail(email)) {
            throw new EmailAlreadyUsedException(email);
        }
        UserEntity user = new UserEntity(email, passwordEncoder.encode(request.password()),
                request.name().trim(), Role.CUSTOMER);
        return users.save(user);
    }

    public AppUserDetails login(String email, String password, HttpServletRequest request,
                                HttpServletResponse response) {
        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(normalize(email), password));

        if (request.getSession(false) != null) {
            request.changeSessionId();
        }
        SecurityContext context = contextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        contextHolder.setContext(context);
        contextRepository.saveContext(context, request, response);

        return (AppUserDetails) authentication.getPrincipal();
    }

    static String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    public static class AppUserDetails implements UserDetails, CredentialsContainer {
        @Serial
        private static final long serialVersionUID = 1L;

        private final Long id;
        private final String email;
        private final String name;
        private final Role role;
        private String passwordHash;

        public AppUserDetails(Long id, String email, String name, Role role, String passwordHash) {
            this.id = id;
            this.email = email;
            this.name = name;
            this.role = role;
            this.passwordHash = passwordHash;
        }

        public static AppUserDetails from(UserEntity user) {
            return new AppUserDetails(user.getId(), user.getEmail(), user.getName(), user.getRole(),
                    user.getPasswordHash());
        }

        public Long getId() {
            return id;
        }

        public String getEmail() {
            return email;
        }

        public String getName() {
            return name;
        }

        public Role getRole() {
            return role;
        }

        @Override
        public Collection<? extends GrantedAuthority> getAuthorities() {
            return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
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
            return true;
        }

        @Override
        public boolean isCredentialsNonExpired() {
            return true;
        }

        @Override
        public boolean isEnabled() {
            return true;
        }

        @Override
        public void eraseCredentials() {
            passwordHash = null;
        }
    }

    @Service
    public static class AppUserDetailsService implements UserDetailsService {
        private final UserRepository users;

        public AppUserDetailsService(UserRepository users) {
            this.users = users;
        }

        @Override
        public UserDetails loadUserByUsername(String email) {
            String normalized = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
            return users.findByEmail(normalized)
                    .map(AppUserDetails::from)
                    .orElseThrow(() -> new UsernameNotFoundException("No user " + normalized));
        }
    }

    public static class EmailAlreadyUsedException extends RuntimeException {
        @Serial
        private static final long serialVersionUID = 1L;

        public EmailAlreadyUsedException(String email) {
            super("An account with " + email + " already exists");
        }
    }
}

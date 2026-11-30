package com.pizzalicious.config;

import com.pizzalicious.model.entity.UserEntity;
import com.pizzalicious.model.entity.UserEntity.Role;
import com.pizzalicious.repository.UserRepository;
import com.pizzalicious.service.ReceiptService.ReceiptFileWriter;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.file.Path;
import java.time.Clock;
import java.time.ZoneId;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.csrf.CsrfTokenRequestHandler;
import org.springframework.security.web.csrf.XorCsrfTokenRequestAttributeHandler;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Configuration
@EnableScheduling
public class AppConfig {
    @Bean
    Clock clock(AppProperties properties) {
        return Clock.system(properties.zoneId());
    }

    @Bean
    ReceiptFileWriter receiptFileWriter(AppProperties properties) {
        return new ReceiptFileWriter(properties.receiptsPath());
    }

    @ConfigurationProperties(prefix = "app")
    public record AppProperties(
            String receiptsDir,
            String timeZone,
            Map<String, Integer> promoCodes,
            Employee employee) {
        public AppProperties {
            if (receiptsDir == null || receiptsDir.isBlank()) {
                receiptsDir = "receipts";
            }
            if (timeZone == null || timeZone.isBlank()) {
                timeZone = "America/Los_Angeles";
            }
            promoCodes = promoCodes == null ? Map.of() : promoCodes.entrySet().stream()
                    .collect(Collectors.toUnmodifiableMap(
                            e -> e.getKey().toUpperCase(Locale.ROOT), Map.Entry::getValue));
            if (employee == null) {
                employee = new Employee(null, null, null);
            }
        }

        public Path receiptsPath() {
            return Path.of(receiptsDir);
        }

        public ZoneId zoneId() {
            return ZoneId.of(timeZone);
        }

        public record Employee(String email, String password, String name) {
        }
    }

    @Configuration
    public static class SecurityConfig {
        @Bean
        SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
            http
                    .csrf(csrf -> csrf
                            .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                            .csrfTokenRequestHandler(new SpaCsrfTokenRequestHandler()))
                    .authorizeHttpRequests(auth -> auth
                            .dispatcherTypeMatchers(DispatcherType.ASYNC, DispatcherType.ERROR).permitAll()
                            .requestMatchers("/error").permitAll()
                            .requestMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login").permitAll()
                            .requestMatchers(HttpMethod.GET, "/api/auth/csrf", "/api/menu").permitAll()
                            .requestMatchers("/actuator/health/**", "/actuator/info").permitAll()
                            .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                            .requestMatchers("/api/kitchen/**").hasRole("EMPLOYEE")
                            .requestMatchers("/api/orders/**").hasRole("CUSTOMER")
                            .anyRequest().authenticated())
                    .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                    .formLogin(AbstractHttpConfigurer::disable)
                    .httpBasic(AbstractHttpConfigurer::disable)
                    .logout(logout -> logout
                            .logoutUrl("/api/auth/logout")
                            .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)));
            return http.build();
        }

        @Bean
        PasswordEncoder passwordEncoder() {
            return PasswordEncoderFactories.createDelegatingPasswordEncoder();
        }

        @Bean
        @SuppressWarnings("deprecation")
        AuthenticationManager authenticationManager(UserDetailsService userDetailsService, PasswordEncoder passwordEncoder) {
            DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
            provider.setUserDetailsService(userDetailsService);
            provider.setPasswordEncoder(passwordEncoder);
            return new ProviderManager(provider);
        }
    }

    static final class SpaCsrfTokenRequestHandler implements CsrfTokenRequestHandler {
        private final CsrfTokenRequestHandler plain = new CsrfTokenRequestAttributeHandler();
        private final CsrfTokenRequestHandler xor = new XorCsrfTokenRequestAttributeHandler();

        @Override
        public void handle(HttpServletRequest request, HttpServletResponse response, Supplier<CsrfToken> csrfToken) {
            xor.handle(request, response, csrfToken);
            csrfToken.get();
        }

        @Override
        public String resolveCsrfTokenValue(HttpServletRequest request, CsrfToken csrfToken) {
            String headerValue = request.getHeader(csrfToken.getHeaderName());
            return (StringUtils.hasText(headerValue) ? plain : xor).resolveCsrfTokenValue(request, csrfToken);
        }
    }

    @Component
    public static class EmployeeAccountInitializer implements ApplicationRunner {
        private static final Logger log = LoggerFactory.getLogger(EmployeeAccountInitializer.class);

        private final AppProperties properties;
        private final UserRepository users;
        private final PasswordEncoder passwordEncoder;

        public EmployeeAccountInitializer(AppProperties properties, UserRepository users, PasswordEncoder passwordEncoder) {
            this.properties = properties;
            this.users = users;
            this.passwordEncoder = passwordEncoder;
        }

        @Override
        @Transactional
        public void run(ApplicationArguments args) {
            AppProperties.Employee employee = properties.employee();
            if (employee.email() == null || employee.email().isBlank()
                    || employee.password() == null || employee.password().isBlank()) {
                log.warn("No app.employee.email/password set - no kitchen account created");
                return;
            }
            String email = employee.email().trim().toLowerCase(Locale.ROOT);
            if (users.existsByEmail(email)) {
                return;
            }
            String name = employee.name() == null || employee.name().isBlank() ? "Kitchen" : employee.name();
            users.save(new UserEntity(email, passwordEncoder.encode(employee.password()), name, Role.EMPLOYEE));
            log.info("Created kitchen account {}", email);
        }
    }

    @Configuration
    public static class OpenApiConfig {
        @Bean
        OpenAPI pizzaLiciousApi() {
            return new OpenAPI().info(new Info()
                    .title("PIZZA-licious API")
                    .version("v1")
                    .description("Log in with POST /api/auth/login first; the session cookie is sent automatically."));
        }

        @Bean
        GroupedOpenApi customerApi() {
            return GroupedOpenApi.builder()
                    .group("customer")
                    .pathsToMatch("/api/auth/**", "/api/menu", "/api/orders/**")
                    .build();
        }

        @Bean
        GroupedOpenApi kitchenApi() {
            return GroupedOpenApi.builder()
                    .group("kitchen")
                    .pathsToMatch("/api/auth/**", "/api/kitchen/**")
                    .build();
        }
    }
}

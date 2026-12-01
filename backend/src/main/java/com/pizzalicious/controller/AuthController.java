package com.pizzalicious.controller;

import com.pizzalicious.service.AuthService;
import com.pizzalicious.service.AuthService.AppUserDetails;
import com.pizzalicious.view.AuthDtos;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @Operation(summary = "Sets the XSRF-TOKEN cookie. Call once before the first POST.")
    @GetMapping("/csrf")
    public ResponseEntity<Void> csrf(CsrfToken token) {
        token.getToken();
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Create a customer account and log in")
    @PostMapping("/register")
    public ResponseEntity<AuthDtos.UserResponse> register(@Valid @RequestBody AuthDtos.RegisterRequest body,
                                                          HttpServletRequest request,
                                                          HttpServletResponse response) {
        authService.registerCustomer(body);
        AppUserDetails user = authService.login(body.email(), body.password(), request, response);
        return ResponseEntity.status(HttpStatus.CREATED).body(AuthDtos.UserResponse.from(user));
    }

    @PostMapping("/login")
    public AuthDtos.UserResponse login(@Valid @RequestBody AuthDtos.LoginRequest body,
                                       HttpServletRequest request, HttpServletResponse response) {
        return AuthDtos.UserResponse.from(authService.login(body.email(), body.password(), request, response));
    }

    @Operation(summary = "The logged-in user, or 401")
    @GetMapping("/me")
    public AuthDtos.UserResponse me(@AuthenticationPrincipal AppUserDetails user) {
        return AuthDtos.UserResponse.from(user);
    }
}

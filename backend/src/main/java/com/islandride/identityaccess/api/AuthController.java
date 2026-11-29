package com.islandride.identityaccess.api;

import com.islandride.core.security.ClientIpResolver;
import com.islandride.core.security.RateLimitService;
import com.islandride.core.security.UserPrincipal;
import com.islandride.identityaccess.dto.*;
import com.islandride.identityaccess.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication & Access Management", description = "Endpoints for user registration, JWT login, token rotation, and password lifecycle")
public class AuthController {

    private final AuthService authService;
    private final ClientIpResolver clientIpResolver;
    private final RateLimitService rateLimitService;

    @Value("${islandride.security.cookie.name:refresh_token}")
    private String cookieName;

    @Value("${islandride.security.cookie.secure:false}")
    private boolean cookieSecure;

    @Value("${islandride.security.cookie.same-site:Lax}")
    private String cookieSameSite;

    @Value("${islandride.security.cookie.path:/}")
    private String cookiePath;

    public AuthController(AuthService authService,
                          ClientIpResolver clientIpResolver,
                          RateLimitService rateLimitService) {
        this.authService = authService;
        this.clientIpResolver = clientIpResolver;
        this.rateLimitService = rateLimitService;
    }

    @PostMapping("/register")
    @Operation(summary = "Tourist self-registration")
    public ResponseEntity<UserDto> register(@Valid @RequestBody RegisterRequest request,
                                            HttpServletRequest httpRequest) {
        String clientIp = clientIpResolver.resolveClientIp(httpRequest);
        rateLimitService.checkLimit("auth:register:ip:" + clientIp, 30, Duration.ofMinutes(15));
        UserDto registered = authService.registerTourist(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(registered);
    }

    @PostMapping("/login")
    @Operation(summary = "Authenticate user with email and password, issuing access JWT and HttpOnly refresh cookie")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request,
                                              HttpServletRequest httpRequest,
                                              HttpServletResponse response) {
        String clientIp = clientIpResolver.resolveClientIp(httpRequest);
        AuthService.AuthResult result = authService.login(request, clientIp);
        setRefreshCookie(response, result.rawRefreshToken());
        return ResponseEntity.ok(result.response());
    }

    @PostMapping("/google")
    @Operation(summary = "Authenticate user via Google ID Token with account type selection ('TOURIST' or 'PARTNER')")
    public ResponseEntity<AuthResponse> googleLogin(@Valid @RequestBody com.islandride.identityaccess.dto.GoogleAuthRequest request,
                                                    HttpServletRequest httpRequest,
                                                    HttpServletResponse response) {
        String clientIp = clientIpResolver.resolveClientIp(httpRequest);
        AuthService.AuthResult result = authService.authenticateGoogle(request, clientIp);
        setRefreshCookie(response, result.rawRefreshToken());
        return ResponseEntity.ok(result.response());
    }

    @PostMapping("/otp/send")
    @Operation(summary = "Send 6-digit OTP to mobile phone with 60s cooldown and rate limiting")
    public ResponseEntity<SendOtpResponse> sendOtp(@Valid @RequestBody SendOtpRequest request,
                                                  HttpServletRequest httpRequest) {
        String clientIp = clientIpResolver.resolveClientIp(httpRequest);
        SendOtpResponse response = authService.sendMobileOtp(request, clientIp);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/otp/verify")
    @Operation(summary = "Verify 6-digit mobile OTP and log in / register customer")
    public ResponseEntity<AuthResponse> verifyOtp(@Valid @RequestBody VerifyOtpRequest request,
                                                  HttpServletRequest httpRequest,
                                                  HttpServletResponse response) {
        String clientIp = clientIpResolver.resolveClientIp(httpRequest);
        AuthService.AuthResult result = authService.verifyMobileOtp(request, clientIp);
        setRefreshCookie(response, result.rawRefreshToken());
        return ResponseEntity.ok(result.response());
    }

    @PostMapping("/admin/login")
    @Operation(summary = "Dedicated Administrator authentication endpoint for admin.islandride.in entry point")
    public ResponseEntity<AuthResponse> adminLogin(@Valid @RequestBody com.islandride.identityaccess.dto.AdminLoginRequest request,
                                                   HttpServletRequest httpRequest,
                                                   HttpServletResponse response) {
        String clientIp = clientIpResolver.resolveClientIp(httpRequest);
        AuthService.AuthResult result = authService.adminLogin(request, clientIp);
        setRefreshCookie(response, result.rawRefreshToken());
        return ResponseEntity.ok(result.response());
    }

    @PostMapping("/refresh")
    @Operation(summary = "Rotate refresh token and issue new short-lived access JWT")
    public ResponseEntity<AuthResponse> refresh(HttpServletRequest request,
                                                HttpServletResponse response,
                                                @RequestBody(required = false) Map<String, String> body) {
        String rawRefreshToken = extractRefreshCookie(request);
        if (rawRefreshToken == null && body != null && body.containsKey("refreshToken")) {
            rawRefreshToken = body.get("refreshToken");
        }

        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        AuthService.AuthResult result = authService.refresh(rawRefreshToken);
        setRefreshCookie(response, result.rawRefreshToken());
        return ResponseEntity.ok(result.response());
    }

    @PostMapping("/logout")
    @Operation(summary = "Revoke refresh token and clear HttpOnly cookie")
    public ResponseEntity<Map<String, String>> logout(HttpServletRequest request,
                                                      HttpServletResponse response,
                                                      @RequestBody(required = false) Map<String, String> body) {
        String rawRefreshToken = extractRefreshCookie(request);
        if (rawRefreshToken == null && body != null && body.containsKey("refreshToken")) {
            rawRefreshToken = body.get("refreshToken");
        }
        if (rawRefreshToken != null && !rawRefreshToken.isBlank()) {
            authService.logout(rawRefreshToken);
        }
        clearRefreshCookie(response);
        return ResponseEntity.ok(Map.of("message", "Logged out successfully"));
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Initiate password reset flow for registered email")
    public ResponseEntity<Map<String, String>> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request,
                                                              HttpServletRequest httpRequest) {
        String clientIp = clientIpResolver.resolveClientIp(httpRequest);
        rateLimitService.checkLimit("auth:forgot-password:ip:" + clientIp, 10, Duration.ofMinutes(15));
        String rawEmail = (request != null && request.email() != null) ? request.email().trim().toLowerCase(Locale.ROOT) : "";
        String accountKey = "auth:forgot-password:account:" + RateLimitService.sha256Hex(rawEmail);
        rateLimitService.checkLimit(accountKey, 5, Duration.ofMinutes(15));

        authService.forgotPassword(request);
        return ResponseEntity.ok(Map.of("message", "If an account exists with this email, a password reset link has been dispatched"));
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Reset password using valid reset token")
    public ResponseEntity<Map<String, String>> resetPassword(@Valid @RequestBody ResetPasswordRequest request,
                                                            HttpServletRequest httpRequest) {
        String clientIp = clientIpResolver.resolveClientIp(httpRequest);
        rateLimitService.checkLimit("auth:reset-password:ip:" + clientIp, 10, Duration.ofMinutes(15));
        String rawToken = (request != null && request.token() != null) ? request.token().trim() : "";
        String tokenKey = "auth:reset-password:token:" + RateLimitService.sha256Hex(rawToken);
        rateLimitService.checkLimit(tokenKey, 5, Duration.ofMinutes(15));

        authService.resetPassword(request);
        return ResponseEntity.ok(Map.of("message", "Password has been successfully updated"));
    }

    @PostMapping("/verify-email")
    @Operation(summary = "Verify account email address using verification token")
    public ResponseEntity<Map<String, String>> verifyEmail(@Valid @RequestBody VerifyEmailRequest request,
                                                           HttpServletRequest httpRequest) {
        String clientIp = clientIpResolver.resolveClientIp(httpRequest);
        rateLimitService.checkLimit("auth:verify-email:ip:" + clientIp, 15, Duration.ofMinutes(15));
        authService.verifyEmail(request);
        return ResponseEntity.ok(Map.of("message", "Email has been successfully verified"));
    }

    @PostMapping("/resend-verification")
    @Operation(summary = "Resend email verification token")
    public ResponseEntity<Map<String, String>> resendVerification(@Valid @RequestBody ResendVerificationRequest request,
                                                                 HttpServletRequest httpRequest) {
        String clientIp = clientIpResolver.resolveClientIp(httpRequest);
        rateLimitService.checkLimit("auth:resend-verification:ip:" + clientIp, 10, Duration.ofMinutes(15));
        String rawEmail = (request != null && request.email() != null) ? request.email().trim().toLowerCase(Locale.ROOT) : "";
        String accountKey = "auth:resend-verification:account:" + RateLimitService.sha256Hex(rawEmail);
        rateLimitService.checkLimit(accountKey, 3, Duration.ofMinutes(15));

        authService.resendVerificationEmail(request);
        return ResponseEntity.ok(Map.of("message", "If an unverified account exists with this email, a verification link has been sent."));
    }

    @PostMapping("/change-password")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Change password for the authenticated user")
    public ResponseEntity<Map<String, String>> changePassword(@AuthenticationPrincipal UserPrincipal principal,
                                                              @Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(principal.getId(), request);
        return ResponseEntity.ok(Map.of("message", "Password updated successfully"));
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Retrieve current authenticated user details")
    public ResponseEntity<UserDto> getCurrentUser(@AuthenticationPrincipal UserPrincipal principal) {
        UserDto userDto = authService.getCurrentUser(principal.getId());
        return ResponseEntity.ok(userDto);
    }

    @GetMapping("/csrf")
    @Operation(summary = "Initializes CSRF token and sets XSRF-TOKEN cookie for Single Page Application")
    public ResponseEntity<Map<String, String>> getCsrfToken(CsrfToken csrfToken) {
        return ResponseEntity.ok(Map.of(
                "token", csrfToken != null ? csrfToken.getToken() : "",
                "headerName", csrfToken != null ? csrfToken.getHeaderName() : "X-XSRF-TOKEN",
                "parameterName", csrfToken != null ? csrfToken.getParameterName() : "_csrf"
        ));
    }

    private void setRefreshCookie(HttpServletResponse response, String rawRefreshToken) {
        ResponseCookie cookie = ResponseCookie.from(cookieName, rawRefreshToken)
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite(cookieSameSite)
                .path(cookiePath)
                .maxAge(Duration.ofDays(7))
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private void clearRefreshCookie(HttpServletResponse response) {
        ResponseCookie cookie = ResponseCookie.from(cookieName, "")
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite(cookieSameSite)
                .path(cookiePath)
                .maxAge(0)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private String extractRefreshCookie(HttpServletRequest request) {
        if (request.getCookies() == null) {
            return null;
        }
        for (Cookie cookie : request.getCookies()) {
            if (cookieName.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }
}


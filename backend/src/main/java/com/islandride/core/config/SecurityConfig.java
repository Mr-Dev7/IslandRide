package com.islandride.core.config;

import com.islandride.core.security.CustomAccessDeniedHandler;
import com.islandride.core.security.JwtAuthenticationEntryPoint;
import com.islandride.core.security.JwtAuthenticationFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint;
    private final CustomAccessDeniedHandler customAccessDeniedHandler;

    @Value("${islandride.security.cors.allowed-origins:http://localhost:4200,http://127.0.0.1:4200}")
    private List<String> allowedOrigins;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter,
                          JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint,
                          CustomAccessDeniedHandler customAccessDeniedHandler) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.jwtAuthenticationEntryPoint = jwtAuthenticationEntryPoint;
        this.customAccessDeniedHandler = customAccessDeniedHandler;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .headers(headers -> headers
                .contentSecurityPolicy(csp -> csp
                    .policyDirectives("default-src 'self'; script-src 'self' 'unsafe-inline' https://checkout.razorpay.com; style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; img-src 'self' data: https:; font-src 'self' https://fonts.gstatic.com data:; connect-src 'self' https://api.razorpay.com https://lumberjack.razorpay.com; frame-src 'self' https://api.razorpay.com https://checkout.razorpay.com; frame-ancestors 'none'")
                )
                .permissionsPolicyHeader(permissions -> permissions
                    .policy("camera=(), microphone=(), geolocation=(), payment=(self \"https://checkout.razorpay.com\")")
                )
                .httpStrictTransportSecurity(hsts -> hsts
                    .includeSubDomains(true)
                    .maxAgeInSeconds(31536000)
                )
                .frameOptions(frame -> frame.deny())
                .contentTypeOptions(contentType -> {})
                .referrerPolicy(referrer -> referrer.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
            )
            .csrf(csrf -> csrf
                .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
                .ignoringRequestMatchers(
                    "/api/v1/auth/login",
                    "/api/v1/auth/google",
                    "/api/v1/auth/otp/**",
                    "/api/v1/auth/admin/login",
                    "/api/v1/auth/register",
                    "/api/v1/auth/forgot-password",
                    "/api/v1/auth/reset-password",
                    "/api/v1/auth/verify-email",
                    "/api/v1/auth/resend-verification",
                    "/api/v1/partners/register",
                    "/api/v1/cabs/quote",
                    "/api/v1/cabs/bookings",
                    "/api/v1/payments/webhooks/**",
                    "/api/v1/health",
                    "/actuator/health",
                    "/actuator/health/**",
                    "/actuator/info",
                    "/v3/api-docs/**",
                    "/swagger-ui/**",
                    "/swagger-ui.html"
                )
            )
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(exceptions -> exceptions
                .authenticationEntryPoint(jwtAuthenticationEntryPoint)
                .accessDeniedHandler(customAccessDeniedHandler)
            )
            .authorizeHttpRequests(auth -> auth
                // Public Authentication, Onboarding, Infrastructure & Documentation Endpoints
                .requestMatchers(
                    "/api/v1/auth/login",
                    "/api/v1/auth/google",
                    "/api/v1/auth/otp/**",
                    "/api/v1/auth/admin/login",
                    "/api/v1/auth/register",
                    "/api/v1/auth/refresh",
                    "/api/v1/auth/logout",
                    "/api/v1/auth/forgot-password",
                    "/api/v1/auth/reset-password",
                    "/api/v1/auth/verify-email",
                    "/api/v1/auth/resend-verification",
                    "/api/v1/auth/csrf",
                    "/api/v1/partners/register",
                    "/api/v1/health",
                    "/actuator/health",
                    "/actuator/health/**",
                    "/actuator/info",
                    "/v3/api-docs/**",
                    "/swagger-ui/**",
                    "/swagger-ui.html"
                ).permitAll()

                // Sensitive Actuator Management Telemetry Endpoints Require Administrative Authorization
                .requestMatchers("/actuator/**").hasRole("SUPER_ADMIN")

                // Public Geography, Category, Shop & Marketplace Discovery Endpoints (Read-Only)
                .requestMatchers(HttpMethod.GET,
                    "/api/v1/locations/**",
                    "/api/v1/categories/**",
                    "/api/v1/document-types/**",
                    "/api/v1/vehicles/**",
                    "/api/v1/shops/**",
                    "/api/v1/marketplace/**",
                    "/api/v1/cabs/**",
                    "/api/v1/registration-forms/**",
                    "/api/v1/media/vehicle-images/**"
                ).permitAll()

                // Public Inbound Payment Gateway Webhooks (Signature verified by HMAC before parse)
                .requestMatchers(HttpMethod.POST, "/api/v1/payments/webhooks/**").permitAll()

                // Public / Guest Price Preview Quote & Cab Bookings
                .requestMatchers(HttpMethod.GET, "/api/v1/public/bookings/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/cabs/quote", "/api/v1/cabs/bookings").permitAll()

                // Administrative Governance Portal Endpoints
                .requestMatchers("/api/v1/admin/**").hasAnyRole(
                    "SUPER_ADMIN",
                    "OPERATIONS_ADMIN",
                    "FINANCE_ADMIN",
                    "SUPPORT_AGENT"
                )

                // Partner Application for authenticated users (e.g. tourists applying to become partners)
                .requestMatchers("/api/v1/partners/apply", "/api/v1/partners/onboarding/**").authenticated()

                // Partner Fleet Management Portal Endpoints
                .requestMatchers("/api/v1/partners/**").hasAnyRole(
                    "PARTNER_OWNER",
                    "PARTNER_MANAGER",
                    "PARTNER_STAFF"
                )

                // Tourist Self-Service Endpoints
                .requestMatchers("/api/v1/tourist/**").hasRole("TOURIST")

                // All other business endpoints require authentication
                .anyRequest().authenticated()
            )
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration authenticationConfiguration) throws Exception {
        return authenticationConfiguration.getAuthenticationManager();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(allowedOrigins);
        configuration.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(Arrays.asList(
            "Authorization",
            "Content-Type",
            "X-Correlation-ID",
            "Idempotency-Key",
            "X-XSRF-TOKEN"
        ));
        configuration.setExposedHeaders(List.of("X-Correlation-ID", "Retry-After", "Set-Cookie"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}

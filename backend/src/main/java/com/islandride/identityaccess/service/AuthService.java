package com.islandride.identityaccess.service;

import com.islandride.core.exception.BusinessRuleException;
import com.islandride.core.exception.RateLimitExceededException;
import com.islandride.core.security.JwtTokenProvider;
import com.islandride.core.security.RateLimitService;
import com.islandride.core.security.RefreshTokenService;
import com.islandride.core.security.UserPrincipal;
import com.islandride.identityaccess.domain.*;
import com.islandride.identityaccess.dto.*;
import com.islandride.identityaccess.repository.EmailVerificationTokenRepository;
import com.islandride.identityaccess.repository.MobileOtpRepository;
import com.islandride.identityaccess.repository.PasswordResetTokenRepository;
import com.islandride.identityaccess.repository.RoleRepository;
import com.islandride.identityaccess.repository.UserRepository;
import com.islandride.partner.domain.Business;
import com.islandride.partner.domain.PartnerStaff;
import com.islandride.partner.repository.BusinessRepository;
import com.islandride.partner.repository.PartnerStaffRepository;
import com.islandride.usermanagement.domain.TouristProfile;
import com.islandride.usermanagement.repository.TouristProfileRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final TouristProfileRepository touristProfileRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final EmailVerificationTokenRepository emailVerificationTokenRepository;
    private final PartnerStaffRepository partnerStaffRepository;
    private final BusinessRepository businessRepository;
    private final GoogleTokenVerifierService googleTokenVerifierService;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final RefreshTokenService refreshTokenService;
    private final EmailService emailService;
    private final RateLimitService rateLimitService;
    private final MobileOtpRepository mobileOtpRepository;
    private final SmsService smsService;
    private final String dummyPasswordHash;
    private final boolean requireEmailVerification;
    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${islandride.sms.cooldown-seconds:60}")
    private long otpCooldownSeconds = 60;

    @Value("${islandride.sms.expiry-minutes:5}")
    private long otpExpiryMinutes = 5;

    @Value("${islandride.sms.max-attempts:3}")
    private int otpMaxAttempts = 3;

    public static final int IP_MAX_LOGIN_ATTEMPTS = 30;
    public static final Duration IP_RATE_LIMIT_WINDOW = Duration.ofMinutes(15);
    public static final int ACCOUNT_MAX_FAILED_ATTEMPTS = 5;
    public static final Duration ACCOUNT_RATE_LIMIT_WINDOW = Duration.ofMinutes(15);

    public AuthService(UserRepository userRepository,
                       RoleRepository roleRepository,
                       TouristProfileRepository touristProfileRepository,
                       PasswordResetTokenRepository passwordResetTokenRepository,
                       EmailVerificationTokenRepository emailVerificationTokenRepository,
                       PartnerStaffRepository partnerStaffRepository,
                       BusinessRepository businessRepository,
                       GoogleTokenVerifierService googleTokenVerifierService,
                       PasswordEncoder passwordEncoder,
                       JwtTokenProvider jwtTokenProvider,
                       RefreshTokenService refreshTokenService,
                       EmailService emailService,
                       RateLimitService rateLimitService,
                       MobileOtpRepository mobileOtpRepository,
                       SmsService smsService,
                       @Value("${islandride.security.require-email-verification:false}") boolean requireEmailVerification) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.touristProfileRepository = touristProfileRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.emailVerificationTokenRepository = emailVerificationTokenRepository;
        this.partnerStaffRepository = partnerStaffRepository;
        this.businessRepository = businessRepository;
        this.googleTokenVerifierService = googleTokenVerifierService;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.refreshTokenService = refreshTokenService;
        this.emailService = emailService;
        this.rateLimitService = rateLimitService;
        this.mobileOtpRepository = mobileOtpRepository;
        this.smsService = smsService;
        this.requireEmailVerification = requireEmailVerification;
        this.dummyPasswordHash = passwordEncoder.encode("IslandRideSecurityDummySaltForTimingProtection");
    }

    public static record AuthResult(AuthResponse response, String rawRefreshToken) {}

    @Transactional
    public UserDto registerTourist(RegisterRequest request) {
        if (userRepository.existsByEmail(request.email().trim().toLowerCase(Locale.ROOT))) {
            throw new BusinessRuleException("An account with this email address already exists");
        }

        if (request.phone() != null && !request.phone().isBlank() && userRepository.existsByPhone(request.phone().trim())) {
            throw new BusinessRuleException("An account with this phone number already exists");
        }

        Role touristRole = roleRepository.findByName(RoleType.ROLE_TOURIST.name())
                .orElseThrow(() -> new IllegalStateException("ROLE_TOURIST not seeded in database"));

        User user = new User();
        user.setEmail(request.email().trim().toLowerCase(Locale.ROOT));
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        user.setPhone(request.phone() != null ? request.phone().trim() : null);
        user.setStatus(requireEmailVerification ? UserStatus.PENDING_VERIFICATION : UserStatus.ACTIVE);
        user.addRole(touristRole);

        User savedUser = userRepository.save(user);

        // Initialize TouristProfile
        TouristProfile touristProfile = new TouristProfile();
        touristProfile.setUser(savedUser);
        touristProfileRepository.save(touristProfile);

        // Generate email verification token and dispatch verification email
        String rawVerificationToken = UUID.randomUUID().toString();
        String verificationTokenHash = RefreshTokenService.hashToken(rawVerificationToken);
        EmailVerificationToken verificationToken = new EmailVerificationToken();
        verificationToken.setUser(savedUser);
        verificationToken.setTokenHash(verificationTokenHash);
        verificationToken.setExpiresAt(Instant.now().plus(24, ChronoUnit.HOURS));
        verificationToken.setUsed(false);
        emailVerificationTokenRepository.save(verificationToken);

        emailService.sendWelcomeEmail(savedUser.getEmail(), savedUser.getFirstName());
        emailService.sendEmailVerification(savedUser.getEmail(), rawVerificationToken);

        return toUserDto(savedUser, null);
    }

    @Transactional
    public AuthResult login(LoginRequest request) {
        return login(request, null);
    }

    @Transactional
    public AuthResult login(LoginRequest request, String clientIp) {
        // 1. IP-based login protection (30 attempts per 15 minutes)
        // Evaluated before database lookup and expensive password hashing
        String effectiveIp = (clientIp != null && !clientIp.isBlank()) ? clientIp.trim() : "unknown";
        rateLimitService.checkLimit("auth:login:ip:" + effectiveIp, IP_MAX_LOGIN_ATTEMPTS, IP_RATE_LIMIT_WINDOW);

        // 2. Account normalization and privacy-preserving bucket key construction
        String rawEmail = (request != null && request.email() != null) ? request.email() : "";
        String normalizedEmail = rawEmail.trim().toLowerCase(Locale.ROOT);
        String accountBucketKey = "auth:login:account:" + RateLimitService.sha256Hex(normalizedEmail);

        // 3. Account-based failed-login pre-check (5 failed attempts per 15 minutes)
        // Returns HTTP 429 if account is currently blocked without evaluating credentials
        rateLimitService.checkLimitWithoutIncrement(accountBucketKey, ACCOUNT_MAX_FAILED_ATTEMPTS, ACCOUNT_RATE_LIMIT_WINDOW);

        // 4. Credential verification with strict timing-attack and account-enumeration resistance
        Optional<User> userOpt = userRepository.findByEmail(normalizedEmail);
        if (userOpt.isEmpty()) {
            String digitsOnly = rawEmail.replaceAll("[^0-9]", "");
            if (digitsOnly.length() >= 10) {
                String last10 = digitsOnly.substring(digitsOnly.length() - 10);
                List<User> phoneUsers = userRepository.findByPhoneDigits(last10, rawEmail.trim());
                if (!phoneUsers.isEmpty()) {
                    userOpt = Optional.of(phoneUsers.get(0));
                }
            }
        }
        String rawPassword = (request != null && request.password() != null) ? request.password() : "";

        if (userOpt.isEmpty()) {
            // Non-existent account: execute dummy hash check to equalize execution timing
            passwordEncoder.matches(rawPassword, this.dummyPasswordHash);
            RateLimitService.RateLimitResult rateLimitResult =
                    rateLimitService.tryAcquire(accountBucketKey, ACCOUNT_MAX_FAILED_ATTEMPTS, ACCOUNT_RATE_LIMIT_WINDOW);
            if (!rateLimitResult.allowed()) {
                throw new RateLimitExceededException("Rate limit exceeded. Please try again shortly.", rateLimitResult.retryAfterSeconds());
            }
            throw new BadCredentialsException("Invalid email or password");
        }

        User user = userOpt.get();
        if (!passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
            // Bad password: record failed attempt against the normalized account identifier
            RateLimitService.RateLimitResult rateLimitResult =
                    rateLimitService.tryAcquire(accountBucketKey, ACCOUNT_MAX_FAILED_ATTEMPTS, ACCOUNT_RATE_LIMIT_WINDOW);
            if (!rateLimitResult.allowed()) {
                throw new RateLimitExceededException("Rate limit exceeded. Please try again shortly.", rateLimitResult.retryAfterSeconds());
            }
            throw new BadCredentialsException("Invalid email or password");
        }

        // 5. Account status enforcement
        if (user.getStatus() == UserStatus.LOCKED) {
            throw new LockedException("User account is locked due to security policy");
        }

        if (user.getStatus() == UserStatus.PENDING_VERIFICATION) {
            throw new DisabledException("User account email is pending verification. Please verify your email.");
        }

        if (user.getStatus() == UserStatus.DISABLED || user.getStatus() == UserStatus.SUSPENDED) {
            throw new DisabledException("User account is inactive or suspended");
        }

        // 6. Role & login mode enforcement
        List<String> roleNames = user.getRoles().stream().map(Role::getName).toList();
        boolean hasAdminRole = roleNames.stream().anyMatch(r -> r.contains("ADMIN") || r.equals("ROLE_SUPPORT_AGENT"));
        boolean hasPartnerRole = roleNames.stream().anyMatch(r -> r.startsWith("ROLE_PARTNER"));
        boolean hasTouristRole = roleNames.contains("ROLE_TOURIST");

        String mode = request != null && request.loginMode() != null ? request.loginMode().trim().toUpperCase(Locale.ROOT) : null;

        if ("ADMIN".equals(mode)) {
            if (!hasAdminRole) {
                throw new org.springframework.security.access.AccessDeniedException("Administrative access required.");
            }
        } else if ("TOURIST".equals(mode)) {
            if (hasAdminRole) {
                throw new org.springframework.security.access.AccessDeniedException("Admin accounts are restricted to the Administrative Portal (admin.islandride.in)");
            }
        } else if ("PARTNER".equals(mode)) {
            if (hasAdminRole && !hasPartnerRole) {
                throw new org.springframework.security.access.AccessDeniedException("Admin accounts are restricted to the Administrative Portal (admin.islandride.in)");
            }
            if (!hasPartnerRole) {
                throw new org.springframework.security.access.AccessDeniedException("This account is not registered as a partner business. Please apply to become a partner.");
            }
        } else {
            // Unspecified mode (public login) - if admin, disallow public portal entry
            if (hasAdminRole) {
                throw new org.springframework.security.access.AccessDeniedException("Admin accounts are restricted to the Administrative Portal (admin.islandride.in)");
            }
        }

        // 7. Successful authentication: clear/reset failed-attempt history for this account
        rateLimitService.resetLimit(accountBucketKey, ACCOUNT_MAX_FAILED_ATTEMPTS, ACCOUNT_RATE_LIMIT_WINDOW);

        // 8. Token generation and response building
        final Long targetUserId = user.getId();
        Optional<Business> businessOpt = businessRepository.findByOwnerUserId(targetUserId)
                .or(() -> partnerStaffRepository.findFirstByUserIdAndActiveTrueOrderByIdAsc(targetUserId).map(PartnerStaff::getBusiness));
        Long businessId = businessOpt.map(Business::getId).orElse(null);
        String verificationStatus = businessOpt.map(b -> b.getVerificationStatus().name()).orElse(null);

        UserPrincipal principal = UserPrincipal.create(user, businessId);
        String accessToken = jwtTokenProvider.generateAccessToken(principal);
        String rawRefreshToken = refreshTokenService.createRefreshToken(user);

        UserDto userDto = toUserDto(user, businessId, verificationStatus);
        AuthResponse response = AuthResponse.of(accessToken, jwtTokenProvider.getAccessTokenExpirationMs(), userDto);

        return new AuthResult(response, rawRefreshToken);
    }

    @Transactional
    public AuthResult refresh(String rawOldRefreshToken) {
        RefreshTokenService.RotationResult result = refreshTokenService.rotateRefreshToken(rawOldRefreshToken);
        User user = result.getUser();

        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new DisabledException("Account status does not permit token refresh");
        }

        Long businessId = partnerStaffRepository.findFirstByUserIdAndActiveTrueOrderByIdAsc(user.getId())
                .map(staff -> staff.getBusiness().getId())
                .orElse(null);

        UserPrincipal principal = UserPrincipal.create(user, businessId);
        String accessToken = jwtTokenProvider.generateAccessToken(principal);

        UserDto userDto = toUserDto(user, businessId);
        AuthResponse response = AuthResponse.of(accessToken, jwtTokenProvider.getAccessTokenExpirationMs(), userDto);

        return new AuthResult(response, result.getRawNewToken());
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        refreshTokenService.revokeRefreshToken(rawRefreshToken);
    }

    @Transactional
    public void forgotPassword(ForgotPasswordRequest request) {
        userRepository.findByEmail(request.email().trim().toLowerCase(Locale.ROOT)).ifPresentOrElse(user -> {
            passwordResetTokenRepository.markAllUsedForUser(user.getId());

            String rawToken = UUID.randomUUID().toString();
            String tokenHash = RefreshTokenService.hashToken(rawToken);

            PasswordResetToken resetToken = new PasswordResetToken();
            resetToken.setUser(user);
            resetToken.setTokenHash(tokenHash);
            resetToken.setExpiresAt(Instant.now().plus(15, ChronoUnit.MINUTES));
            resetToken.setUsed(false);

            passwordResetTokenRepository.save(resetToken);
            emailService.sendPasswordResetEmail(user.getEmail(), rawToken);
        }, () -> {
            // Mitigate execution timing differences for non-existent accounts
            RefreshTokenService.hashToken("IslandRideSecurityDummySaltForTimingProtection");
        });
    }

    @Transactional
    public void verifyEmail(VerifyEmailRequest request) {
        String tokenHash = RefreshTokenService.hashToken(request.token().trim());
        EmailVerificationToken verificationToken = emailVerificationTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new BusinessRuleException("Invalid or expired email verification token"));

        if (verificationToken.isUsed() || verificationToken.getExpiresAt().isBefore(Instant.now())) {
            throw new BusinessRuleException("Email verification token is invalid or has expired");
        }

        User user = verificationToken.getUser();
        if (user.getStatus() == UserStatus.PENDING_VERIFICATION) {
            user.setStatus(UserStatus.ACTIVE);
            userRepository.saveAndFlush(user);
        }

        touristProfileRepository.findByUserId(user.getId()).ifPresent(profile -> {
            profile.setVerificationStatus("VERIFIED");
            touristProfileRepository.saveAndFlush(profile);
        });

        verificationToken.setUsed(true);
        emailVerificationTokenRepository.saveAndFlush(verificationToken);
    }

    @Transactional
    public void resendVerificationEmail(ResendVerificationRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        userRepository.findByEmail(normalizedEmail).ifPresentOrElse(user -> {
            emailVerificationTokenRepository.markAllUsedForUser(user.getId());

            String rawToken = UUID.randomUUID().toString();
            String tokenHash = RefreshTokenService.hashToken(rawToken);

            EmailVerificationToken verificationToken = new EmailVerificationToken();
            verificationToken.setUser(user);
            verificationToken.setTokenHash(tokenHash);
            verificationToken.setExpiresAt(Instant.now().plus(24, ChronoUnit.HOURS));
            verificationToken.setUsed(false);

            emailVerificationTokenRepository.save(verificationToken);
            emailService.sendEmailVerification(user.getEmail(), rawToken);
        }, () -> {
            RefreshTokenService.hashToken("IslandRideSecurityDummySaltForTimingProtection");
        });
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        String tokenHash = RefreshTokenService.hashToken(request.token().trim());
        PasswordResetToken resetToken = passwordResetTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new BusinessRuleException("Invalid or expired password reset token"));

        if (resetToken.isUsed() || resetToken.getExpiresAt().isBefore(Instant.now())) {
            throw new BusinessRuleException("Password reset token is invalid or has expired");
        }

        User user = resetToken.getUser();
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.saveAndFlush(user);

        resetToken.setUsed(true);
        passwordResetTokenRepository.saveAndFlush(resetToken);

        refreshTokenService.revokeAllTokensForUser(user.getId());
    }

    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessRuleException("User not found"));

        if (!passwordEncoder.matches(request.oldPassword(), user.getPasswordHash())) {
            throw new BadCredentialsException("Current password does not match");
        }

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.saveAndFlush(user);

        refreshTokenService.revokeAllTokensForUser(user.getId());
    }

    @Transactional(readOnly = true)
    public UserDto getCurrentUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessRuleException("User not found"));

        Long businessId = partnerStaffRepository.findFirstByUserIdAndActiveTrueOrderByIdAsc(user.getId())
                .map(staff -> staff.getBusiness().getId())
                .orElse(null);

        return toUserDto(user, businessId);
    }

    public static UserDto toUserDto(User user, Long businessId) {
        return toUserDto(user, businessId, null);
    }

    public static UserDto toUserDto(User user, Long businessId, String verificationStatus) {
        List<String> roles = user.getRoles().stream()
                .map(Role::getName)
                .sorted()
                .collect(Collectors.toList());

        return new UserDto(
                user.getPublicId(),
                user.getEmail(),
                user.getFirstName(),
                user.getLastName(),
                user.getPhone(),
                user.getStatus().name(),
                roles,
                businessId,
                verificationStatus
        );
    }

    @Transactional
    public AuthResult authenticateGoogle(com.islandride.identityaccess.dto.GoogleAuthRequest request, String clientIp) {
        String effectiveIp = (clientIp != null && !clientIp.isBlank()) ? clientIp.trim() : "unknown";
        rateLimitService.checkLimit("auth:google:ip:" + effectiveIp, IP_MAX_LOGIN_ATTEMPTS, IP_RATE_LIMIT_WINDOW);

        GoogleTokenVerifierService.GoogleUserInfo googleInfo = googleTokenVerifierService.verifyToken(request.idToken());
        String email = googleInfo.email().trim().toLowerCase(Locale.ROOT);
        String accountType = request.accountType() != null ? request.accountType().trim().toUpperCase(Locale.ROOT) : "TOURIST";

        Role touristRole = roleRepository.findByName(RoleType.ROLE_TOURIST.name())
                .orElseThrow(() -> new IllegalStateException("ROLE_TOURIST role not seeded"));

        Optional<User> userOpt = userRepository.findByEmail(email);
        User user;

        if (userOpt.isEmpty()) {
            // New user via Google: Auto-provision unified account with ROLE_TOURIST
            user = new User();
            user.setEmail(email);
            user.setFirstName(googleInfo.firstName());
            user.setLastName(googleInfo.lastName());
            user.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString()));
            user.setStatus(UserStatus.ACTIVE);
            user.addRole(touristRole);
            user = userRepository.save(user);

            TouristProfile profile = new TouristProfile();
            profile.setUser(user);
            touristProfileRepository.save(profile);
        } else {
            user = userOpt.get();
            // Unified account: ensure ROLE_TOURIST is linked to account
            if (!user.getRoles().contains(touristRole)) {
                user.addRole(touristRole);
                user = userRepository.save(user);
            }
        }

        if (user.getStatus() == UserStatus.LOCKED || user.getStatus() == UserStatus.DISABLED || user.getStatus() == UserStatus.SUSPENDED) {
            throw new DisabledException("User account is locked or suspended: " + user.getStatus());
        }

        final Long targetUserId = user.getId();
        Optional<Business> businessOpt = businessRepository.findByOwnerUserId(targetUserId)
                .or(() -> partnerStaffRepository.findFirstByUserIdAndActiveTrueOrderByIdAsc(targetUserId).map(PartnerStaff::getBusiness));
        Long businessId = businessOpt.map(Business::getId).orElse(null);
        String verificationStatus = businessOpt.map(b -> b.getVerificationStatus().name()).orElse("NOT_REGISTERED");

        UserPrincipal principal = UserPrincipal.create(user, businessId);
        String accessToken = jwtTokenProvider.generateAccessToken(principal);
        String rawRefreshToken = refreshTokenService.createRefreshToken(user);

        UserDto userDto = toUserDto(user, businessId, verificationStatus);
        AuthResponse response = AuthResponse.of(accessToken, jwtTokenProvider.getAccessTokenExpirationMs(), userDto);
        return new AuthResult(response, rawRefreshToken);
    }

    @Transactional
    public AuthResult adminLogin(com.islandride.identityaccess.dto.AdminLoginRequest request, String clientIp) {
        LoginRequest loginReq = new LoginRequest(request.email(), request.password(), "ADMIN");
        return login(loginReq, clientIp);
    }

    @Transactional
    public SendOtpResponse sendMobileOtp(SendOtpRequest request, String clientIp) {
        String effectiveIp = (clientIp != null && !clientIp.isBlank()) ? clientIp.trim() : "unknown";
        rateLimitService.checkLimit("auth:otp:ip:" + effectiveIp, 15, Duration.ofMinutes(15));

        String mobile = request.cleanMobileNumber();
        String countryCode = request.effectiveCountryCode();

        Optional<MobileOtpVerification> existingOpt =
                mobileOtpRepository.findTopByMobileNumberAndCountryCodeAndVerifiedFalseOrderByCreatedAtDesc(mobile, countryCode);

        if (existingOpt.isPresent()) {
            MobileOtpVerification existing = existingOpt.get();
            if (existing.isInCooldown()) {
                long remainingSeconds = Duration.between(Instant.now(), existing.getCooldownUntil()).getSeconds();
                if (remainingSeconds < 1) remainingSeconds = 1;
                throw new BusinessRuleException("Please wait " + remainingSeconds + " seconds before requesting another OTP.");
            }
        }

        int codeInt = 100000 + secureRandom.nextInt(900000);
        String otpCode = String.valueOf(codeInt);

        Instant expiresAt = Instant.now().plus(otpExpiryMinutes, ChronoUnit.MINUTES);
        Instant cooldownUntil = Instant.now().plus(otpCooldownSeconds, ChronoUnit.SECONDS);

        MobileOtpVerification verification = new MobileOtpVerification(
                mobile, countryCode, passwordEncoder.encode(otpCode), expiresAt, cooldownUntil, otpMaxAttempts
        );
        mobileOtpRepository.save(verification);

        smsService.sendOtp(countryCode, mobile, otpCode);

        String devOtp = smsService.isMockMode() ? otpCode : null;
        return new SendOtpResponse("OTP sent successfully to " + countryCode + " " + mobile,
                otpCooldownSeconds, otpExpiryMinutes * 60, devOtp);
    }

    @Transactional
    public AuthResult verifyMobileOtp(VerifyOtpRequest request, String clientIp) {
        String effectiveIp = (clientIp != null && !clientIp.isBlank()) ? clientIp.trim() : "unknown";
        rateLimitService.checkLimit("auth:otp-verify:ip:" + effectiveIp, 30, Duration.ofMinutes(15));

        String mobile = request.cleanMobileNumber();
        String countryCode = request.effectiveCountryCode();

        MobileOtpVerification verification = mobileOtpRepository
                .findTopByMobileNumberAndCountryCodeAndVerifiedFalseOrderByCreatedAtDesc(mobile, countryCode)
                .orElseThrow(() -> new BusinessRuleException("No active OTP found for this mobile number. Please request an OTP."));

        if (verification.isExpired()) {
            throw new BusinessRuleException("OTP has expired. Please request a new OTP.");
        }

        if (verification.isExhausted()) {
            throw new BusinessRuleException("Maximum verification attempts exceeded. Please request a new OTP.");
        }

        if (!passwordEncoder.matches(request.otp().trim(), verification.getOtpHash())) {
            verification.incrementAttempts();
            mobileOtpRepository.save(verification);
            int remaining = verification.getMaxAttempts() - verification.getAttemptsCount();
            if (remaining <= 0) {
                throw new BusinessRuleException("Maximum attempts exceeded. This OTP has been invalidated. Please request a new OTP.");
            }
            throw new BadCredentialsException("Invalid OTP code. " + remaining + " attempt(s) remaining.");
        }

        verification.setVerified(true);
        mobileOtpRepository.save(verification);

        // Find existing user or auto-provision Tourist account
        List<User> matchingUsers = userRepository.findByPhoneDigits(mobile, countryCode + " " + mobile);
        User user;
        if (!matchingUsers.isEmpty()) {
            user = matchingUsers.get(0);
        } else {
            String generatedEmail = "phone." + mobile + "@tourist.islandride.in";
            if (userRepository.existsByEmail(generatedEmail)) {
                generatedEmail = "phone." + mobile + "." + UUID.randomUUID().toString().substring(0, 6) + "@tourist.islandride.in";
            }
            user = new User();
            user.setEmail(generatedEmail);
            user.setPhone(countryCode + " " + mobile);
            user.setFirstName("Island");
            user.setLastName("Traveler");
            user.setStatus(UserStatus.ACTIVE);
            user.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString()));

            Role touristRole = roleRepository.findByName(RoleType.ROLE_TOURIST.name())
                    .orElseThrow(() -> new IllegalStateException("ROLE_TOURIST not seeded in database"));
            user.addRole(touristRole);
            user = userRepository.save(user);

            TouristProfile touristProfile = new TouristProfile();
            touristProfile.setUser(user);
            touristProfileRepository.save(touristProfile);
        }

        if (user.getStatus() == UserStatus.LOCKED) {
            throw new LockedException("User account is locked due to security policy");
        }
        if (user.getStatus() == UserStatus.DISABLED || user.getStatus() == UserStatus.SUSPENDED) {
            throw new DisabledException("User account is inactive or suspended");
        }

        final Long targetUserId = user.getId();
        Optional<Business> businessOpt = businessRepository.findByOwnerUserId(targetUserId)
                .or(() -> partnerStaffRepository.findFirstByUserIdAndActiveTrueOrderByIdAsc(targetUserId).map(PartnerStaff::getBusiness));
        Long businessId = businessOpt.map(Business::getId).orElse(null);
        String verificationStatus = businessOpt.map(b -> b.getVerificationStatus().name()).orElse("NOT_REGISTERED");

        UserPrincipal principal = UserPrincipal.create(user, businessId);
        String accessToken = jwtTokenProvider.generateAccessToken(principal);
        String rawRefreshToken = refreshTokenService.createRefreshToken(user);

        UserDto userDto = toUserDto(user, businessId, verificationStatus);
        AuthResponse response = AuthResponse.of(accessToken, jwtTokenProvider.getAccessTokenExpirationMs(), userDto);

        return new AuthResult(response, rawRefreshToken);
    }
}


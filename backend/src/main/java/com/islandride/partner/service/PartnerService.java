package com.islandride.partner.service;

import com.islandride.core.exception.BusinessRuleException;
import com.islandride.core.exception.ResourceNotFoundException;
import com.islandride.core.security.RefreshTokenService;
import com.islandride.core.security.UserPrincipal;
import com.islandride.geography.domain.Island;
import com.islandride.geography.repository.IslandRepository;
import com.islandride.identityaccess.domain.EmailVerificationToken;
import com.islandride.identityaccess.domain.Role;
import com.islandride.identityaccess.domain.RoleType;
import com.islandride.identityaccess.domain.User;
import com.islandride.identityaccess.domain.UserStatus;
import com.islandride.identityaccess.repository.EmailVerificationTokenRepository;
import com.islandride.identityaccess.repository.RoleRepository;
import com.islandride.identityaccess.repository.UserRepository;
import com.islandride.identityaccess.service.EmailService;
import com.islandride.partner.domain.Business;
import com.islandride.partner.domain.PartnerStaff;
import com.islandride.partner.domain.ServiceType;
import com.islandride.partner.domain.VerificationStatus;
import com.islandride.partner.dto.BusinessDto;
import com.islandride.partner.dto.PartnerRegisterRequest;
import com.islandride.partner.repository.BusinessRepository;
import com.islandride.partner.repository.PartnerStaffRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class PartnerService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final BusinessRepository businessRepository;
    private final PartnerStaffRepository partnerStaffRepository;
    private final IslandRepository islandRepository;
    private final EmailVerificationTokenRepository emailVerificationTokenRepository;
    private final EmailService emailService;
    private final PasswordEncoder passwordEncoder;
    private final boolean requireEmailVerification;

    public PartnerService(UserRepository userRepository,
                          RoleRepository roleRepository,
                          BusinessRepository businessRepository,
                          PartnerStaffRepository partnerStaffRepository,
                          IslandRepository islandRepository,
                          EmailVerificationTokenRepository emailVerificationTokenRepository,
                          EmailService emailService,
                          PasswordEncoder passwordEncoder,
                          @Value("${islandride.security.require-email-verification:false}") boolean requireEmailVerification) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.businessRepository = businessRepository;
        this.partnerStaffRepository = partnerStaffRepository;
        this.islandRepository = islandRepository;
        this.emailVerificationTokenRepository = emailVerificationTokenRepository;
        this.emailService = emailService;
        this.passwordEncoder = passwordEncoder;
        this.requireEmailVerification = requireEmailVerification;
    }

    @Transactional
    public BusinessDto registerPartner(PartnerRegisterRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        Optional<User> existingUserOpt = userRepository.findByEmail(email);

        Role ownerRole = roleRepository.findByName(RoleType.ROLE_PARTNER_OWNER.name())
                .orElseThrow(() -> new IllegalStateException("ROLE_PARTNER_OWNER role not seeded"));

        User targetUser;
        if (existingUserOpt.isPresent()) {
            targetUser = existingUserOpt.get();
            // Verify account ownership and ensure no duplicate partner business
            if (businessRepository.findByOwnerUserId(targetUser.getId()).isPresent()) {
                throw new BusinessRuleException("A partner business is already registered for this account");
            }
            if (!passwordEncoder.matches(request.password(), targetUser.getPasswordHash())) {
                throw new BusinessRuleException("Incorrect password for existing account. Please verify credentials to link your partner application.");
            }
            if (!targetUser.getRoles().contains(ownerRole)) {
                targetUser.addRole(ownerRole);
                targetUser = userRepository.save(targetUser);
            }
        } else {
            if (userRepository.existsByPhone(request.phone().trim())) {
                throw new BusinessRuleException("An account with this phone number already exists");
            }

            // 1. Create Partner Owner User (Status dependent on email verification policy)
            User user = new User();
            user.setEmail(email);
            user.setPasswordHash(passwordEncoder.encode(request.password()));
            user.setFirstName(request.firstName().trim());
            user.setLastName(request.lastName().trim());
            user.setPhone(request.phone().trim());
            user.setStatus(requireEmailVerification ? UserStatus.PENDING_VERIFICATION : UserStatus.ACTIVE);
            user.addRole(ownerRole);

            targetUser = userRepository.save(user);

            // Dispatch verification token for partner owner
            String rawToken = UUID.randomUUID().toString();
            String tokenHash = RefreshTokenService.hashToken(rawToken);
            EmailVerificationToken verificationToken = new EmailVerificationToken();
            verificationToken.setUser(targetUser);
            verificationToken.setTokenHash(tokenHash);
            verificationToken.setExpiresAt(Instant.now().plus(24, ChronoUnit.HOURS));
            verificationToken.setUsed(false);
            emailVerificationTokenRepository.save(verificationToken);

            emailService.sendWelcomeEmail(targetUser.getEmail(), targetUser.getFirstName());
            emailService.sendEmailVerification(targetUser.getEmail(), rawToken);
        }

        // 2. Create Partner Business (Strict Separation: VerificationStatus DRAFT / Unapproved)
        Business business = new Business();
        business.setOwnerUser(targetUser);
        business.setLegalName(request.legalName().trim());
        business.setTradeName(request.tradeName().trim());
        business.setGstin(request.gstin() != null && !request.gstin().isBlank() ? request.gstin().trim() : null);
        business.setPanNumber(request.panNumber() != null && !request.panNumber().isBlank() ? request.panNumber().trim() : null);
        business.setVerificationStatus(VerificationStatus.DRAFT);
        business.setCommissionRate(new BigDecimal("4.00"));
        business.setPrimaryIsland(resolvePrimaryIsland(request.primaryIslandId()));
        business.addService(resolveServiceType(request.serviceType()));

        Business savedBusiness = businessRepository.save(business);

        // 3. Create PartnerStaff Record for owner with default operational permissions
        PartnerStaff staff = new PartnerStaff();
        staff.setBusiness(savedBusiness);
        staff.setUser(targetUser);
        staff.setRoleInBusiness("OWNER");
        staff.setActive(true);
        staff.setCanRecordHandover(true);
        staff.setCanCollectOfflinePayments(true);
        staff.setCanMarkNoShow(true);

        partnerStaffRepository.save(staff);

        return toBusinessDto(savedBusiness);
    }

    @Transactional
    public BusinessDto applyPartner(UserPrincipal principal, com.islandride.partner.dto.PartnerApplyRequest request) {
        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + principal.getId()));

        if (businessRepository.findByOwnerUserId(user.getId()).isPresent()) {
            throw new BusinessRuleException("A partner application has already been submitted for this account.");
        }

        Role ownerRole = roleRepository.findByName(RoleType.ROLE_PARTNER_OWNER.name())
                .orElseThrow(() -> new IllegalStateException("ROLE_PARTNER_OWNER role not seeded"));

        if (!user.getRoles().contains(ownerRole)) {
            user.addRole(ownerRole);
            user = userRepository.save(user);
        }

        if (request.phone() != null && !request.phone().isBlank() && (user.getPhone() == null || user.getPhone().isBlank())) {
            user.setPhone(request.phone().trim());
            user = userRepository.save(user);
        }

        Business business = new Business();
        business.setOwnerUser(user);
        business.setLegalName(request.legalName().trim());
        business.setTradeName(request.tradeName().trim());
        business.setGstin(request.gstin() != null && !request.gstin().isBlank() ? request.gstin().trim() : null);
        business.setPanNumber(request.panNumber() != null && !request.panNumber().isBlank() ? request.panNumber().trim() : null);
        business.setVerificationStatus(VerificationStatus.DRAFT);
        business.setCommissionRate(new BigDecimal("4.00"));
        business.setPrimaryIsland(resolvePrimaryIsland(request.primaryIslandId()));
        business.addService(resolveServiceType(request.serviceType()));

        Business savedBusiness = businessRepository.save(business);

        PartnerStaff staff = new PartnerStaff();
        staff.setBusiness(savedBusiness);
        staff.setUser(user);
        staff.setRoleInBusiness("OWNER");
        staff.setActive(true);
        staff.setCanRecordHandover(true);
        staff.setCanCollectOfflinePayments(true);
        staff.setCanMarkNoShow(true);

        partnerStaffRepository.save(staff);

        return toBusinessDto(savedBusiness);
    }

    @Transactional
    public BusinessDto createPartnerManually(com.islandride.administration.dto.AdminPartnerDtos.AdminCreatePartnerRequest request) {
        String email = request.ownerEmail().trim().toLowerCase(Locale.ROOT);
        Optional<User> existingUserOpt = userRepository.findByEmail(email);

        Role ownerRole = roleRepository.findByName(RoleType.ROLE_PARTNER_OWNER.name())
                .orElseThrow(() -> new IllegalStateException("ROLE_PARTNER_OWNER role not seeded"));

        User targetUser;
        if (existingUserOpt.isPresent()) {
            targetUser = existingUserOpt.get();
            if (businessRepository.findByOwnerUserId(targetUser.getId()).isPresent()) {
                throw new BusinessRuleException("A partner business already exists for user: " + email);
            }
            if (!targetUser.getRoles().contains(ownerRole)) {
                targetUser.addRole(ownerRole);
                targetUser = userRepository.save(targetUser);
            }
        } else {
            User user = new User();
            user.setEmail(email);
            user.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString())); // Temporary secure random hash
            user.setFirstName(request.ownerFirstName().trim());
            user.setLastName(request.ownerLastName().trim());
            user.setPhone(request.ownerPhone().trim());
            user.setStatus(UserStatus.ACTIVE);
            user.addRole(ownerRole);
            targetUser = userRepository.save(user);
        }

        Business business = new Business();
        business.setOwnerUser(targetUser);
        business.setLegalName(request.legalName().trim());
        business.setTradeName(request.tradeName().trim());
        business.setGstin(request.gstin() != null && !request.gstin().isBlank() ? request.gstin().trim() : null);
        business.setPanNumber(request.panNumber() != null && !request.panNumber().isBlank() ? request.panNumber().trim() : null);
        business.setVerificationStatus(request.autoVerify() ? VerificationStatus.APPROVED : VerificationStatus.DRAFT);
        business.setCommissionRate(request.commissionRate() != null ? request.commissionRate() : new BigDecimal("4.00"));
        business.setPrimaryIsland(resolvePrimaryIsland(null));
        business.addService(ServiceType.RENTAL);

        Business savedBusiness = businessRepository.save(business);

        PartnerStaff staff = new PartnerStaff();
        staff.setBusiness(savedBusiness);
        staff.setUser(targetUser);
        staff.setRoleInBusiness("OWNER");
        staff.setActive(true);
        staff.setCanRecordHandover(true);
        staff.setCanCollectOfflinePayments(true);
        staff.setCanMarkNoShow(true);

        partnerStaffRepository.save(staff);

        return toBusinessDto(savedBusiness);
    }

    @Transactional(readOnly = true)
    public BusinessDto getMyBusiness(UserPrincipal principal) {
        // Find by ownership or staff membership
        return businessRepository.findByOwnerUserId(principal.getId())
                .or(() -> partnerStaffRepository.findFirstByUserIdAndActiveTrueOrderByIdAsc(principal.getId()).map(PartnerStaff::getBusiness))
                .map(this::toBusinessDto)
                .orElseThrow(() -> new ResourceNotFoundException("No active business associated with current account"));
    }

    @Transactional(readOnly = true)
    public List<BusinessDto> getMyBusinesses(UserPrincipal principal) {
        return partnerStaffRepository.findAllByUserIdAndActiveTrue(principal.getId()).stream()
                .map(PartnerStaff::getBusiness)
                .map(this::toBusinessDto)
                .collect(Collectors.toList());
    }

    @Transactional
    public BusinessDto updateMyBusiness(UserPrincipal principal, BusinessDto updateRequest) {
        Business business = businessRepository.findByOwnerUserId(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Business not found or caller is not authorized owner"));

        if (updateRequest.tradeName() != null && !updateRequest.tradeName().isBlank()) {
            business.setTradeName(updateRequest.tradeName().trim());
        }
        if (updateRequest.legalName() != null && !updateRequest.legalName().isBlank()) {
            business.setLegalName(updateRequest.legalName().trim());
        }
        if (updateRequest.gstin() != null) {
            business.setGstin(updateRequest.gstin().trim());
        }
        if (updateRequest.panNumber() != null) {
            business.setPanNumber(updateRequest.panNumber().trim());
        }
        if (updateRequest.primaryIslandId() != null) {
            islandRepository.findById(updateRequest.primaryIslandId()).ifPresent(business::setPrimaryIsland);
        }
        if (updateRequest.address() != null) {
            business.setAddress(updateRequest.address().trim());
        }
        if (updateRequest.contactPhone() != null) {
            business.setContactPhone(updateRequest.contactPhone().trim());
        }
        if (updateRequest.contactEmail() != null) {
            business.setContactEmail(updateRequest.contactEmail().trim());
        }
        if (updateRequest.description() != null) {
            business.setDescription(updateRequest.description().trim());
        }
        if (updateRequest.logoUrl() != null) {
            business.setLogoUrl(updateRequest.logoUrl().trim());
        }
        if (updateRequest.bannerImageUrl() != null) {
            business.setBannerImageUrl(updateRequest.bannerImageUrl().trim());
        }

        Business saved = businessRepository.save(business);
        return toBusinessDto(saved);
    }

    @Transactional
    public BusinessDto requestServiceCapability(UserPrincipal principal, ServiceType serviceType) {
        Business business = businessRepository.findByOwnerUserId(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Business not found for current owner"));
        business.addService(serviceType);
        Business saved = businessRepository.save(business);
        return toBusinessDto(saved);
    }

    private Island resolvePrimaryIsland(Long islandId) {
        if (islandId != null) {
            return islandRepository.findById(islandId).orElse(null);
        }
        return islandRepository.findByActiveTrueOrderByDisplayOrderAsc().stream().findFirst().orElse(null);
    }

    private ServiceType resolveServiceType(String serviceTypeStr) {
        if (serviceTypeStr != null && !serviceTypeStr.isBlank()) {
            try {
                return ServiceType.valueOf(serviceTypeStr.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {}
        }
        return ServiceType.RENTAL;
    }

    public BusinessDto toBusinessDto(Business business) {
        return new BusinessDto(
                business.getPublicId(),
                business.getLegalName(),
                business.getTradeName(),
                business.getGstin(),
                business.getPanNumber(),
                business.getVerificationStatus().name(),
                business.getRejectionReason(),
                business.getCommissionRate(),
                business.getPrimaryIsland() != null ? business.getPrimaryIsland().getId() : null,
                business.getPrimaryIsland() != null ? business.getPrimaryIsland().getName() : null,
                business.getAddress(),
                business.getContactPhone(),
                business.getContactEmail(),
                business.getDescription(),
                business.getLogoUrl(),
                business.getBannerImageUrl(),
                business.isActive(),
                business.getServices().stream().map(s -> s.getServiceType().name()).collect(Collectors.toList())
        );
    }
}


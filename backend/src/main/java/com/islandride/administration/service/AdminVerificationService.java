package com.islandride.administration.service;

import com.islandride.administration.domain.PartnerVerificationCase;
import com.islandride.administration.dto.AdminVerificationDtos;
import com.islandride.administration.repository.PartnerVerificationCaseRepository;
import com.islandride.cab.domain.CabDriver;
import com.islandride.cab.domain.CabVehicle;
import com.islandride.cab.repository.CabDriverRepository;
import com.islandride.cab.repository.CabVehicleRepository;
import com.islandride.core.exception.ResourceNotFoundException;
import com.islandride.core.security.UserPrincipal;
import com.islandride.identityaccess.domain.User;
import com.islandride.identityaccess.repository.UserRepository;
import com.islandride.partner.domain.Business;
import com.islandride.partner.domain.VerificationStatus;
import com.islandride.partner.repository.BusinessRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class AdminVerificationService {

    private final PartnerVerificationCaseRepository verificationCaseRepository;
    private final BusinessRepository businessRepository;
    private final CabVehicleRepository vehicleRepository;
    private final CabDriverRepository driverRepository;
    private final UserRepository userRepository;

    public AdminVerificationService(PartnerVerificationCaseRepository verificationCaseRepository,
                                    BusinessRepository businessRepository,
                                    CabVehicleRepository vehicleRepository,
                                    CabDriverRepository driverRepository,
                                    UserRepository userRepository) {
        this.verificationCaseRepository = verificationCaseRepository;
        this.businessRepository = businessRepository;
        this.vehicleRepository = vehicleRepository;
        this.driverRepository = driverRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public Page<AdminVerificationDtos.VerificationCaseDto> listVerificationCases(String status, Pageable pageable) {
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            return verificationCaseRepository.findByStatusOrderByCreatedAtDesc(status.toUpperCase(), pageable)
                    .map(this::toDto);
        }
        return verificationCaseRepository.findAllByOrderByCreatedAtDesc(pageable)
                .map(this::toDto);
    }

    @Transactional
    public AdminVerificationDtos.VerificationCaseDto reviewCase(String casePublicId,
                                                               AdminVerificationDtos.ReviewVerificationCaseRequest request,
                                                               UserPrincipal actor) {
        PartnerVerificationCase vCase = verificationCaseRepository.findByPublicId(casePublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Verification case not found: " + casePublicId));

        User reviewer = userRepository.findById(actor.getId()).orElse(null);

        String decision = request.decision().toUpperCase();
        vCase.setStatus(decision);
        vCase.setReviewerNotes(request.reviewerNotes());
        if (request.verificationProviderRef() != null) {
            vCase.setVerificationProviderRef(request.verificationProviderRef());
        }
        vCase.setReviewedByUser(reviewer);
        vCase.setReviewedAt(Instant.now());

        // Update target entity compliance status
        if ("VEHICLE".equalsIgnoreCase(vCase.getTargetEntityType())) {
            vehicleRepository.findById(vCase.getTargetEntityId()).ifPresent(veh -> {
                veh.setVerificationStatus(decision);
                vehicleRepository.save(veh);
            });
        } else if ("DRIVER".equalsIgnoreCase(vCase.getTargetEntityType())) {
            driverRepository.findById(vCase.getTargetEntityId()).ifPresent(drv -> {
                drv.setVerificationStatus(decision);
                driverRepository.save(drv);
            });
        } else if ("BUSINESS".equalsIgnoreCase(vCase.getTargetEntityType())) {
            businessRepository.findById(vCase.getTargetEntityId()).ifPresent(biz -> {
                if ("APPROVED".equalsIgnoreCase(decision)) {
                    biz.setVerificationStatus(VerificationStatus.APPROVED);
                } else if ("REJECTED".equalsIgnoreCase(decision)) {
                    biz.setVerificationStatus(VerificationStatus.REJECTED);
                }
                businessRepository.save(biz);
            });
        }

        PartnerVerificationCase updated = verificationCaseRepository.save(vCase);
        return toDto(updated);
    }

    public AdminVerificationDtos.VerificationCaseDto toDto(PartnerVerificationCase c) {
        return new AdminVerificationDtos.VerificationCaseDto(
                c.getPublicId(),
                c.getBusiness().getPublicId(),
                c.getBusiness().getLegalName(),
                c.getBusiness().getTradeName(),
                c.getTargetEntityType(),
                c.getTargetEntityId(),
                c.getTargetEntityName(),
                c.getVerificationType(),
                c.getStatus(),
                c.isConsentGiven(),
                c.getConsentTimestamp(),
                c.getVerificationProviderRef(),
                c.getReviewerNotes(),
                c.getReviewedByUser() != null ? c.getReviewedByUser().getEmail() : null,
                c.getReviewedAt(),
                c.getCreatedAt()
        );
    }
}

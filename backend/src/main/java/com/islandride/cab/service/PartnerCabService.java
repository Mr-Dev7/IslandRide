package com.islandride.cab.service;

import com.islandride.administration.domain.PartnerVerificationCase;
import com.islandride.administration.repository.PartnerVerificationCaseRepository;
import com.islandride.cab.domain.*;
import com.islandride.cab.dto.CabDtos;
import com.islandride.cab.repository.*;
import com.islandride.core.exception.ResourceNotFoundException;
import com.islandride.geography.domain.Island;
import com.islandride.geography.repository.IslandRepository;
import com.islandride.partner.domain.Business;
import com.islandride.partner.repository.BusinessRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class PartnerCabService {

    private final CabVehicleRepository vehicleRepository;
    private final CabDriverRepository driverRepository;
    private final CabCategoryRepository categoryRepository;
    private final CabDriverDocumentRepository driverDocumentRepository;
    private final CabVehicleDocumentRepository vehicleDocumentRepository;
    private final BusinessRepository businessRepository;
    private final IslandRepository islandRepository;
    private final PartnerVerificationCaseRepository verificationCaseRepository;
    private final CabCatalogService catalogService;

    public PartnerCabService(CabVehicleRepository vehicleRepository,
                             CabDriverRepository driverRepository,
                             CabCategoryRepository categoryRepository,
                             CabDriverDocumentRepository driverDocumentRepository,
                             CabVehicleDocumentRepository vehicleDocumentRepository,
                             BusinessRepository businessRepository,
                             IslandRepository islandRepository,
                             PartnerVerificationCaseRepository verificationCaseRepository,
                             CabCatalogService catalogService) {
        this.vehicleRepository = vehicleRepository;
        this.driverRepository = driverRepository;
        this.categoryRepository = categoryRepository;
        this.driverDocumentRepository = driverDocumentRepository;
        this.vehicleDocumentRepository = vehicleDocumentRepository;
        this.businessRepository = businessRepository;
        this.islandRepository = islandRepository;
        this.verificationCaseRepository = verificationCaseRepository;
        this.catalogService = catalogService;
    }

    @Transactional
    public CabDtos.CabVehicleDto registerVehicle(Long businessId, CabDtos.CreateCabVehicleRequest request) {
        Business business = businessRepository.findById(businessId)
                .orElseThrow(() -> new ResourceNotFoundException("Business not found: " + businessId));

        Island island = islandRepository.findById(request.islandId())
                .orElseThrow(() -> new ResourceNotFoundException("Island not found: " + request.islandId()));

        CabCategory category = categoryRepository.findByCode(request.categoryCode())
                .orElseThrow(() -> new ResourceNotFoundException("Cab category not found: " + request.categoryCode()));

        CabVehicle vehicle = new CabVehicle();
        vehicle.setBusiness(business);
        vehicle.setPrimaryIsland(island);
        vehicle.setCategory(category);
        vehicle.setTitle(request.title());
        vehicle.setMake(request.make());
        vehicle.setModel(request.model());
        vehicle.setModelYear(request.modelYear());
        vehicle.setRegistrationNumber(request.registrationNumber());
        vehicle.setColor(request.color());
        if (request.fuelType() != null) vehicle.setFuelType(request.fuelType());
        if (request.acType() != null) vehicle.setAcType(request.acType());
        vehicle.setSeatingCapacity(request.seatingCapacity());
        vehicle.setLuggageCapacity(request.luggageCapacity());
        vehicle.setBaseDailyRate(request.baseDailyRate());
        vehicle.setBaseHourlyRate(request.baseHourlyRate());
        if (request.includedKmPerDay() != null) vehicle.setIncludedKmPerDay(request.includedKmPerDay());
        if (request.includedKmPerHour() != null) vehicle.setIncludedKmPerHour(request.includedKmPerHour());
        if (request.extraKmRate() != null) vehicle.setExtraKmRate(request.extraKmRate());
        if (request.extraHourRate() != null) vehicle.setExtraHourRate(request.extraHourRate());
        if (request.driverAllowancePerDay() != null) vehicle.setDriverAllowancePerDay(request.driverAllowancePerDay());
        vehicle.setPrimaryImageUrl(request.primaryImageUrl());
        vehicle.setVerificationStatus("PENDING");
        vehicle.setStatus("AVAILABLE");

        CabVehicle saved = vehicleRepository.save(vehicle);

        // Enqueue Verification Case for Admin Compliance Queue
        PartnerVerificationCase vCase = new PartnerVerificationCase();
        vCase.setBusiness(business);
        vCase.setTargetEntityType("VEHICLE");
        vCase.setTargetEntityId(saved.getId());
        vCase.setTargetEntityName(saved.getTitle() + " (" + saved.getRegistrationNumber() + ")");
        vCase.setVerificationType("VEHICLE_COMPLIANCE");
        vCase.setStatus("PENDING");
        verificationCaseRepository.save(vCase);

        return catalogService.toVehicleDto(saved);
    }

    @Transactional
    public CabDtos.CabDriverDto registerDriver(Long businessId, CabDtos.CreateCabDriverRequest request) {
        Business business = businessRepository.findById(businessId)
                .orElseThrow(() -> new ResourceNotFoundException("Business not found: " + businessId));

        CabDriver driver = new CabDriver();
        driver.setBusiness(business);
        driver.setFirstName(request.firstName());
        driver.setLastName(request.lastName());
        driver.setPhone(request.phone());
        driver.setLicenseNumber(request.licenseNumber());
        driver.setLicenseExpiryDate(request.licenseExpiryDate());
        driver.setBadgeNumber(request.badgeNumber());
        driver.setLanguagesSpoken(request.languagesSpoken());
        driver.setVerificationStatus("PENDING");
        driver.setStatus("AVAILABLE");

        CabDriver saved = driverRepository.save(driver);

        // Enqueue Driver Verification Case
        PartnerVerificationCase vCase = new PartnerVerificationCase();
        vCase.setBusiness(business);
        vCase.setTargetEntityType("DRIVER");
        vCase.setTargetEntityId(saved.getId());
        vCase.setTargetEntityName(saved.getFullName() + " (Lic: " + saved.getLicenseNumber() + ")");
        vCase.setVerificationType("DRIVER_COMPLIANCE");
        vCase.setStatus("PENDING");
        verificationCaseRepository.save(vCase);

        return toDriverDto(saved);
    }

    @Transactional(readOnly = true)
    public Page<CabDtos.CabVehicleDto> getPartnerVehicles(Long businessId, Pageable pageable) {
        return vehicleRepository.findByBusinessId(businessId, pageable)
                .map(catalogService::toVehicleDto);
    }

    @Transactional(readOnly = true)
    public Page<CabDtos.CabDriverDto> getPartnerDrivers(Long businessId, Pageable pageable) {
        return driverRepository.findByBusinessId(businessId, pageable)
                .map(this::toDriverDto);
    }

    public CabDtos.CabDriverDto toDriverDto(CabDriver d) {
        return new CabDtos.CabDriverDto(
                d.getPublicId(),
                d.getBusiness().getPublicId(),
                d.getFirstName(),
                d.getLastName(),
                d.getFullName(),
                d.getPhone(),
                d.getLicenseNumber(),
                d.getLicenseExpiryDate(),
                d.getBadgeNumber(),
                d.getLanguagesSpoken(),
                d.getVerificationStatus(),
                d.getStatus()
        );
    }
}


package com.islandride.cab.api;

import com.islandride.cab.dto.CabDtos;
import com.islandride.cab.service.CabBookingService;
import com.islandride.cab.service.PartnerCabService;
import com.islandride.core.security.TenantSecurityService;
import com.islandride.partner.domain.Business;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/partners/cabs")
@PreAuthorize("hasAnyRole('PARTNER_OWNER', 'PARTNER_MANAGER', 'PARTNER_STAFF')")
@Tag(name = "Partner Cab Fleet Operations", description = "Management of cab vehicles, drivers, trip dispatch and assignments")
public class PartnerCabController {

    private final PartnerCabService partnerCabService;
    private final CabBookingService cabBookingService;
    private final TenantSecurityService tenantSecurityService;

    public PartnerCabController(PartnerCabService partnerCabService,
                                CabBookingService cabBookingService,
                                TenantSecurityService tenantSecurityService) {
        this.partnerCabService = partnerCabService;
        this.cabBookingService = cabBookingService;
        this.tenantSecurityService = tenantSecurityService;
    }

    @PostMapping("/vehicles")
    @Operation(summary = "Register a new cab or group transport vehicle in the partner fleet")
    public ResponseEntity<CabDtos.CabVehicleDto> registerVehicle(
            @RequestParam(required = false) String businessPublicId,
            @Valid @RequestBody CabDtos.CreateCabVehicleRequest request) {
        Business business = tenantSecurityService.resolvePartnerBusinessForWrite(businessPublicId);
        return ResponseEntity.ok(partnerCabService.registerVehicle(business.getId(), request));
    }

    @GetMapping("/vehicles")
    @Operation(summary = "List partner cab fleet vehicles")
    public ResponseEntity<Page<CabDtos.CabVehicleDto>> getVehicles(
            @RequestParam(required = false) String businessPublicId,
            @PageableDefault(size = 15, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        Business business = tenantSecurityService.resolvePartnerBusinessForRead(businessPublicId);
        return ResponseEntity.ok(partnerCabService.getPartnerVehicles(business.getId(), pageable));
    }

    @PostMapping("/drivers")
    @Operation(summary = "Register a professional cab driver")
    public ResponseEntity<CabDtos.CabDriverDto> registerDriver(
            @RequestParam(required = false) String businessPublicId,
            @Valid @RequestBody CabDtos.CreateCabDriverRequest request) {
        Business business = tenantSecurityService.resolvePartnerBusinessForWrite(businessPublicId);
        return ResponseEntity.ok(partnerCabService.registerDriver(business.getId(), request));
    }

    @GetMapping("/drivers")
    @Operation(summary = "List registered partner cab drivers")
    public ResponseEntity<Page<CabDtos.CabDriverDto>> getDrivers(
            @RequestParam(required = false) String businessPublicId,
            @PageableDefault(size = 15, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        Business business = tenantSecurityService.resolvePartnerBusinessForRead(businessPublicId);
        return ResponseEntity.ok(partnerCabService.getPartnerDrivers(business.getId(), pageable));
    }

    @GetMapping("/bookings")
    @Operation(summary = "List incoming and active cab bookings for the partner")
    public ResponseEntity<Page<CabDtos.CabBookingDto>> getBookings(
            @RequestParam(required = false) String businessPublicId,
            @PageableDefault(size = 15, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        Business business = tenantSecurityService.resolvePartnerBusinessForRead(businessPublicId);
        return ResponseEntity.ok(cabBookingService.getPartnerBookings(business.getId(), pageable));
    }

    @PostMapping("/bookings/{bookingPublicId}/assign")
    @Operation(summary = "Assign vehicle and driver to a cab booking with concurrency collision checks")
    public ResponseEntity<CabDtos.CabBookingDto> assignTrip(
            @RequestParam(required = false) String businessPublicId,
            @PathVariable String bookingPublicId,
            @Valid @RequestBody CabDtos.AssignCabTripRequest request) {
        Business business = tenantSecurityService.resolvePartnerBusinessForWrite(businessPublicId);
        return ResponseEntity.ok(cabBookingService.assignVehicleAndDriver(
                bookingPublicId, business.getId(), request.cabVehiclePublicId(), request.cabDriverPublicId()
        ));
    }

    @PatchMapping("/bookings/{bookingPublicId}/status")
    @Operation(summary = "Update operational trip status (DRIVER_ASSIGNED, EN_ROUTE, IN_PROGRESS, COMPLETED)")
    public ResponseEntity<CabDtos.CabBookingDto> updateStatus(
            @RequestParam(required = false) String businessPublicId,
            @PathVariable String bookingPublicId,
            @RequestParam String status) {
        Business business = tenantSecurityService.resolvePartnerBusinessForWrite(businessPublicId);
        return ResponseEntity.ok(cabBookingService.updateTripStatus(bookingPublicId, business.getId(), status));
    }
}


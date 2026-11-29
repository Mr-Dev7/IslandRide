package com.islandride.cab.api;

import com.islandride.cab.dto.CabDtos;
import com.islandride.cab.service.CabBookingService;
import com.islandride.cab.service.CabCatalogService;
import com.islandride.core.security.UserPrincipal;
import com.islandride.identityaccess.domain.Role;
import com.islandride.identityaccess.domain.RoleType;
import com.islandride.identityaccess.domain.User;
import com.islandride.identityaccess.domain.UserStatus;
import com.islandride.identityaccess.repository.RoleRepository;
import com.islandride.identityaccess.repository.UserRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/cabs")
@Tag(name = "Cabs & Group Transport", description = "Public catalog, authoritative quotes and bookings for cabs, tempo travellers and minibuses")
public class PublicCabController {

    private final CabCatalogService catalogService;
    private final CabBookingService bookingService;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    public PublicCabController(CabCatalogService catalogService,
                               CabBookingService bookingService,
                               UserRepository userRepository,
                               RoleRepository roleRepository,
                               PasswordEncoder passwordEncoder) {
        this.catalogService = catalogService;
        this.bookingService = bookingService;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @GetMapping("/categories")
    @Operation(summary = "Get active cab and group transport vehicle categories")
    public ResponseEntity<List<CabDtos.CabCategoryDto>> getCategories() {
        return ResponseEntity.ok(catalogService.getActiveCategories());
    }

    @GetMapping("/search")
    @Operation(summary = "Search available cabs and private group transport vehicles")
    public ResponseEntity<List<CabDtos.CabVehicleDto>> searchCabs(
            @RequestParam Long islandId,
            @RequestParam(required = false) String categoryCode,
            @RequestParam(required = false) Integer minSeats) {
        return ResponseEntity.ok(catalogService.searchCabs(islandId, categoryCode, minSeats));
    }

    @PostMapping("/quote")
    @Operation(summary = "Calculate authoritative quote breakdown for cab or group transport")
    public ResponseEntity<CabDtos.CabQuoteResponse> getQuote(
            @Valid @RequestBody CabDtos.CabQuoteRequest request) {
        return ResponseEntity.ok(catalogService.calculateAuthoritativeQuote(request));
    }

    @PostMapping("/bookings")
    @Operation(summary = "Create cab or group transport booking")
    public ResponseEntity<CabDtos.CabBookingDto> createBooking(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CabDtos.CreateCabBookingRequest request) {
        Long customerUserId;
        if (principal != null) {
            customerUserId = principal.getId();
        } else {
            // Find or provision tourist user for seamless booking
            String email = request.customerEmail().trim().toLowerCase();
            customerUserId = userRepository.findByEmail(email)
                    .map(User::getId)
                    .orElseGet(() -> {
                        String[] parts = request.customerName().trim().split("\\s+", 2);
                        User user = new User();
                        user.setEmail(email);
                        user.setFirstName(parts[0]);
                        user.setLastName(parts.length > 1 ? parts[1] : "");
                        user.setPhone(request.customerPhone());
                        user.setStatus(UserStatus.ACTIVE);
                        user.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString()));
                        roleRepository.findByName(RoleType.ROLE_TOURIST.name()).ifPresent(user.getRoles()::add);
                        return userRepository.save(user).getId();
                    });
        }

        CabDtos.CabBookingDto booking = bookingService.createBooking(customerUserId, request);
        return ResponseEntity.ok(booking);
    }

    @GetMapping("/bookings/{reference}")
    @Operation(summary = "Track cab booking by human-readable reference")
    public ResponseEntity<CabDtos.CabBookingDto> getBookingByReference(
            @PathVariable String reference) {
        return ResponseEntity.ok(bookingService.getBookingByReference(reference));
    }
}


package com.islandride.administration.api;

import com.islandride.administration.dto.CustomerDtos.CustomerDetailDto;
import com.islandride.administration.dto.CustomerDtos.CustomerSummaryDto;
import com.islandride.administration.dto.CustomerDtos.UpdateCustomerStatusRequest;
import com.islandride.administration.service.AdminCustomerService;
import com.islandride.booking.dto.BookingDtos.BookingSummaryDto;
import com.islandride.core.security.UserPrincipal;
import com.islandride.identityaccess.domain.UserStatus;
import com.islandride.paymentfinance.dto.PaymentDtos.PaymentSummaryDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/customers")
@Tag(name = "Customer Governance", description = "Endpoints for administering customer accounts, booking histories and status")
public class AdminCustomerController {

    private final AdminCustomerService adminCustomerService;

    public AdminCustomerController(AdminCustomerService adminCustomerService) {
        this.adminCustomerService = adminCustomerService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OPERATIONS_ADMIN', 'SUPPORT_AGENT')")
    @Operation(summary = "List paginated customers with search and status filters")
    public ResponseEntity<Page<CustomerSummaryDto>> listCustomers(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) UserStatus status,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(adminCustomerService.listCustomers(search, status, pageable));
    }

    @GetMapping("/{userId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OPERATIONS_ADMIN', 'SUPPORT_AGENT')")
    @Operation(summary = "Get detailed customer profile, metrics, and verification status")
    public ResponseEntity<CustomerDetailDto> getCustomerDetail(@PathVariable Long userId) {
        return ResponseEntity.ok(adminCustomerService.getCustomerDetail(userId));
    }

    @GetMapping("/{userId}/bookings")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OPERATIONS_ADMIN', 'SUPPORT_AGENT')")
    @Operation(summary = "List customer booking history")
    public ResponseEntity<Page<BookingSummaryDto>> getCustomerBookings(
            @PathVariable Long userId,
            @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(adminCustomerService.getCustomerBookings(userId, pageable));
    }

    @GetMapping("/{userId}/payments")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'FINANCE_ADMIN')")
    @Operation(summary = "List customer payment transaction history")
    public ResponseEntity<List<PaymentSummaryDto>> getCustomerPayments(@PathVariable Long userId) {
        return ResponseEntity.ok(adminCustomerService.getCustomerPayments(userId));
    }

    @PatchMapping("/{userId}/status")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OPERATIONS_ADMIN')")
    @Operation(summary = "Activate, lock or suspend a customer account with mandatory audit reason")
    public ResponseEntity<CustomerDetailDto> updateCustomerStatus(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long userId,
            @Valid @RequestBody UpdateCustomerStatusRequest request) {
        return ResponseEntity.ok(adminCustomerService.updateCustomerStatus(
                principal.getId(), userId, request.status(), request.reason()
        ));
    }
}


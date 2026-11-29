package com.islandride.commission.dto;

import com.islandride.commission.domain.PayoutStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;

public final class PayoutDtos {

    private PayoutDtos() {
    }

    public record CreatePayoutRequest(
            @NotNull(message = "Payout amount is required")
            @DecimalMin(value = "1.00", message = "Payout amount must be at least ₹1.00")
            BigDecimal amount,

            String bankAccountPublicId,
            String notes
    ) {
    }

    public record PayoutRequestDto(
            String publicId,
            Long businessId,
            String businessName,
            BigDecimal amount,
            String currency,
            PayoutStatus status,
            String bankName,
            String accountHolderName,
            String accountNumberMasked,
            String ifscCode,
            String rejectionReason,
            String failureReason,
            String bankUtrReference,
            String adminNotes,
            String requestedByEmail,
            Instant requestedAt,
            Instant processedAt,
            Instant completedAt
    ) {
    }

    public record ApprovePayoutRequest(
            String adminNotes
    ) {
    }

    public record RejectPayoutRequest(
            @NotBlank(message = "Rejection reason is required")
            String reason,
            String adminNotes
    ) {
    }

    public record CompletePayoutRequest(
            @NotBlank(message = "Bank UTR or transfer reference is required")
            String bankUtrReference,
            String adminNotes
    ) {
    }

    public record FailPayoutRequest(
            @NotBlank(message = "Failure reason is required")
            String failureReason,
            String adminNotes
    ) {
    }

    public record PartnerBankAccountDto(
            String publicId,
            String accountHolderName,
            String accountNumberMasked,
            String bankName,
            String branchName,
            String ifscCode,
            boolean isPrimary,
            boolean isVerified
    ) {
    }

    public record AddBankAccountRequest(
            @NotBlank(message = "Account holder name is required")
            String accountHolderName,

            @NotBlank(message = "Account number is required")
            String accountNumber,

            @NotBlank(message = "IFSC code is required")
            String ifscCode,

            @NotBlank(message = "Bank name is required")
            String bankName,

            String branchName,
            Boolean isPrimary
    ) {
    }
}

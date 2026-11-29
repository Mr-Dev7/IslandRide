export type LedgerEntryType =
  | 'BOOKING_EARNING'
  | 'EXTENSION_EARNING'
  | 'PLATFORM_COMMISSION'
  | 'REFUND_ADJUSTMENT'
  | 'CANCELLATION_ADJUSTMENT'
  | 'MANUAL_ADJUSTMENT'
  | 'SETTLEMENT_RESERVATION'
  | 'PAYOUT_COMPLETION'
  | 'RESERVATION_RELEASE';

export type LedgerDirection = 'CREDIT' | 'DEBIT';

export type PayoutStatus =
  | 'PENDING'
  | 'APPROVED'
  | 'PROCESSING'
  | 'COMPLETED'
  | 'REJECTED'
  | 'FAILED';

export interface PartnerFinancialSummaryDto {
  businessId: number;
  businessName: string;
  currency: string;
  totalGrossEarnings: number;
  totalCommissionDeducted: number;
  totalNetEarnings: number;
  totalRefundAdjustments: number;
  totalPayoutsCompleted: number;
  reservedPayoutAmount: number;
  availablePayoutBalance: number;
  pendingSettlementBalance: number;
  minimumPayoutAmount: number;
  eligibleForPayout: boolean;
  primaryBankAccountMasked: string;
}

export interface PartnerLedgerEntryDto {
  publicId: string;
  businessId?: number;
  bookingPublicId?: string;
  bookingReference?: string;
  entryType: LedgerEntryType;
  direction: LedgerDirection;
  grossAmount: number;
  commissionRate?: number;
  commissionAmount?: number;
  netAmount: number;
  currency: string;
  description: string;
  referenceId?: string;
  reversalOfPublicId?: string;
  createdAt: string;
  createdBy?: string;
}

export interface PayoutRequestDto {
  publicId: string;
  businessId?: number;
  businessName?: string;
  amount: number;
  currency: string;
  status: PayoutStatus;
  bankName?: string;
  accountHolderName?: string;
  accountNumberMasked?: string;
  ifscCode?: string;
  rejectionReason?: string;
  failureReason?: string;
  bankUtrReference?: string;
  adminNotes?: string;
  requestedByEmail?: string;
  requestedAt: string;
  processedAt?: string;
  completedAt?: string;
}

export interface PartnerBankAccountDto {
  publicId: string;
  accountHolderName: string;
  accountNumberMasked: string;
  bankName: string;
  branchName?: string;
  ifscCode: string;
  isPrimary: boolean;
  isVerified: boolean;
}

export interface CreatePayoutRequest {
  amount: number;
  bankAccountPublicId?: string;
  notes?: string;
}

export interface AddBankAccountRequest {
  accountHolderName: string;
  accountNumber: string;
  ifscCode: string;
  bankName: string;
  branchName?: string;
  isPrimary?: boolean;
}

export interface ApprovePayoutRequest {
  adminNotes?: string;
}

export interface RejectPayoutRequest {
  reason: string;
  adminNotes?: string;
}

export interface CompletePayoutRequest {
  bankUtrReference: string;
  adminNotes?: string;
}

export interface FailPayoutRequest {
  failureReason: string;
  adminNotes?: string;
}

export interface ManualAdjustmentRequest {
  businessId: number;
  direction: LedgerDirection;
  amount: number;
  description: string;
}


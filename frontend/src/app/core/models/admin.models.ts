export interface DistributionItemDto {
  label: string;
  count: number;
  percentage: number;
}

export interface TrendItemDto {
  periodLabel: string;
  count: number;
  amount: number;
}

export interface CustomerMetrics {
  totalCustomers: number;
  activeCustomers: number;
  suspendedCustomers: number;
  newCustomersLast30Days: number;
}

export interface PartnerMetrics {
  totalPartners: number;
  approvedPartners: number;
  pendingVerification: number;
  suspendedPartners: number;
  rejectedPartners: number;
}

export interface VehicleMetrics {
  totalVehicles: number;
  activeVehicles: number;
  pendingModeration: number;
  pausedVehicles: number;
}

export interface BookingMetrics {
  totalBookings: number;
  pendingApproval: number;
  activeTrips: number;
  completedBookings: number;
  cancelledBookings: number;
}

export interface FinancialMetrics {
  totalRentalRevenue: number;
  grossSecurityDepositsHeld: number;
  platformCommissionsEarned: number;
  convenienceFeesCollected: number;
  refundedAmount: number;
}

export interface PlatformOverviewDto {
  customerMetrics: CustomerMetrics;
  partnerMetrics: PartnerMetrics;
  vehicleMetrics: VehicleMetrics;
  bookingMetrics: BookingMetrics;
  financialMetrics: FinancialMetrics;
  categoryDistribution: DistributionItemDto[];
  verificationStatusDistribution: DistributionItemDto[];
  popularPickupLocations: DistributionItemDto[];
  bookingTrendsLast7Days: TrendItemDto[];
  generatedAt: string;
}

export interface CustomerSummaryDto {
  userId: number;
  publicId: string;
  firstName: string;
  lastName: string;
  email: string;
  phone: string;
  status: 'ACTIVE' | 'SUSPENDED' | 'PENDING_VERIFICATION' | 'INACTIVE';
  isEmailVerified: boolean;
  isPhoneVerified: boolean;
  createdAt: string;
  totalBookings: number;
  totalSpent: number;
}

export interface CustomerDetailDto {
  userId: number;
  publicId: string;
  firstName: string;
  lastName: string;
  email: string;
  phone: string;
  status: 'ACTIVE' | 'SUSPENDED' | 'PENDING_VERIFICATION' | 'INACTIVE';
  isEmailVerified: boolean;
  isPhoneVerified: boolean;
  drivingLicenseNumber?: string;
  drivingLicenseStatus?: string;
  drivingLicenseDocumentUrl?: string;
  createdAt: string;
  roles: string[];
  totalBookings: number;
  totalSpent: number;
}

export interface UpdateCustomerStatusRequest {
  status: string;
  reason: string;
}

export interface AdminPartnerSummaryDto {
  businessId: number;
  publicId: string;
  businessName: string;
  tradeName: string;
  businessType: string;
  ownerEmail: string;
  ownerPhone: string;
  islandName: string;
  hubLocation: string;
  verificationStatus: 'DRAFT' | 'UNDER_REVIEW' | 'APPROVED' | 'REJECTED' | 'SUSPENDED';
  rejectionReason?: string;
  submittedAt?: string;
  totalVehicles: number;
  activeBookings: number;
}

export interface CommissionRecordDto {
  commissionId: number;
  bookingReference: string;
  businessId: number;
  partnerName: string;
  grossRentalAmount: number;
  commissionRate: number;
  commissionAmount: number;
  partnerPayoutAmount: number;
  convenienceFee: number;
  status: string;
  createdAt: string;
}

export interface PartnerCommissionSummaryDto {
  businessId: number;
  businessTradeName: string;
  totalBookings: number;
  totalGrossRevenue: number;
  totalCommission: number;
  totalPartnerPayout: number;
  currentReceivable: number;
}

export interface TicketMessageDto {
  messageId: number;
  senderUserId: number;
  senderName: string;
  senderRole: string;
  messageText: string;
  attachmentUrl?: string;
  isInternal: boolean;
  createdAt: string;
}

export interface SupportTicketSummaryDto {
  ticketId: number;
  publicId: string;
  ticketNumber: string;
  title: string;
  category: 'BOOKING' | 'PAYMENT' | 'VEHICLE_CONDITION' | 'REFUND' | 'PARTNER_DISPUTE' | 'GENERAL_INQUIRY';
  priority: 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
  status: 'OPEN' | 'UNDER_REVIEW' | 'WAITING_FOR_CUSTOMER' | 'WAITING_FOR_PARTNER' | 'IN_PROGRESS' | 'RESOLVED' | 'CLOSED';
  userFullName: string;
  userEmail: string;
  bookingReference?: string;
  assignedToName?: string;
  createdAt: string;
  updatedAt?: string;
  resolvedAt?: string;
}

export interface SupportTicketDetailDto {
  ticketId: number;
  publicId: string;
  ticketNumber: string;
  title: string;
  category: string;
  priority: string;
  status: string;
  userId: number;
  userFullName: string;
  userEmail: string;
  bookingReference?: string;
  assignedToId?: number;
  assignedToName?: string;
  resolutionNotes?: string;
  createdAt: string;
  updatedAt?: string;
  resolvedAt?: string;
  messages: TicketMessageDto[];
}

export interface SystemSettingDto {
  settingKey: string;
  settingValue: string;
  dataType: string;
  description: string;
  isEncrypted: boolean;
  updatedAt: string;
  updatedByEmail?: string;
}

export interface AuditLogDto {
  id: number;
  userId?: number;
  userEmail?: string;
  action: string;
  entityName: string;
  entityId: string;
  oldValue?: string;
  newValue?: string;
  ipAddress?: string;
  correlationId?: string;
  createdAt: string;
}

export interface PageResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  size: number;
  number: number;
}

export interface SubadminUserDto {
  id: number;
  email: string;
  fullName: string;
  phone?: string;
  role: string;
  isActive: boolean;
  permissions: string[];
  createdAt: string;
}

export interface CreateSubadminRequest {
  email: string;
  password: string;
  fullName: string;
  phone?: string;
  role: string;
  permissions: string[];
}

export interface VerificationCaseDto {
  publicId: string;
  businessPublicId: string;
  businessLegalName: string;
  businessTradeName: string;
  targetEntityType: string;
  targetEntityId: number;
  targetEntityName: string;
  verificationType: string;
  status: string;
  consentGiven: boolean;
  consentTimestamp?: string;
  verificationProviderRef?: string;
  reviewerNotes?: string;
  reviewedByAdminEmail?: string;
  reviewedAt?: string;
  createdAt: string;
}

export interface ReviewVerificationCaseRequest {
  decision: string;
  reviewerNotes?: string;
  verificationProviderRef?: string;
}



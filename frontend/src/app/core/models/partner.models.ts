export type FileScanStatus = 'PENDING' | 'SCANNING' | 'CLEAN' | 'INFECTED' | 'FAILED';

export interface BusinessDocumentDto {
  publicId: string;
  businessPublicId?: string;
  documentType: string;
  documentNumber?: string;
  documentUrl: string;
  fileName?: string;
  mimeType?: string;
  fileSizeBytes?: number;
  verificationStatus: 'PENDING' | 'VERIFIED' | 'REJECTED';
  rejectionReason?: string;
  verifiedAt?: string;
  createdAt: string;
  scanStatus?: FileScanStatus;
  scanResult?: string;
  scannedAt?: string;
}

export interface BusinessSummary {
  businessPublicId: string;
  businessName: string;
  legalName?: string;
  verificationStatus: string;
  commissionRatePercentage: number;
  autoApprovalEnabled: boolean;
}

export interface FleetMetrics {
  totalVehicles: number;
  activeVehicles: number;
  pendingReviewVehicles: number;
  pausedVehicles: number;
  maintenanceVehicles: number;
  rejectedVehicles: number;
  expiringDocumentsCount: number;
}

export interface BookingMetrics {
  pendingApprovalCount: number;
  confirmedUpcomingCount: number;
  activeOngoingCount: number;
  completedCount: number;
  cancelledCount: number;
  pendingExtensionRequestsCount: number;
}

export interface AvailabilityMetrics {
  totalOfflineBlocksCount: number;
  activeMaintenanceCount: number;
}

export interface FinancialSummary {
  currency: string;
  grossBookingsAmount: number;
  platformCommissionAmount: number;
  netPartnerEarningsAmount: number;
  pendingSettlementAmount: number;
  receivablesOutstandingAmount: number;
}

export interface DashboardAlertDto {
  alertType: 'CRITICAL' | 'WARNING' | 'INFO';
  title: string;
  message: string;
  actionUrl: string;
}

export interface PartnerDashboardSummaryDto {
  business: BusinessSummary;
  fleet: FleetMetrics;
  bookings: BookingMetrics;
  availability: AvailabilityMetrics;
  financials: FinancialSummary;
  unreadNotificationsCount: number;
  alerts: DashboardAlertDto[];
}

export interface BookingExtensionDto {
  publicId: string;
  bookingPublicId: string;
  requestedEndTime: string;
  originalEndTime: string;
  additionalHours: number;
  additionalPrice: number;
  status: 'PENDING' | 'APPROVED' | 'REJECTED' | 'EXPIRED' | 'CANCELLED';
  notes?: string;
  rejectionReason?: string;
  createdByUserId: number;
  decidedByUserId?: number;
  decidedAt?: string;
  createdAt: string;
}

export interface NotificationDto {
  publicId: string;
  title: string;
  body: string;
  category?: string;
  referenceId?: string;
  isRead: boolean;
  readAt?: string;
  createdAt: string;
}

export interface ScheduleEntryDto {
  entryType: 'BOOKING' | 'OFFLINE_RENTAL' | 'MAINTENANCE' | 'MANUAL_BLOCK' | 'OTHER_BLOCK';
  referenceId: string;
  customerName?: string;
  customerPhone?: string;
  startTime: string;
  endTime: string;
  status: string;
  notes?: string;
}

export interface VehicleScheduleItemDto {
  vehiclePublicId: string;
  vehicleName: string;
  registrationNumber: string;
  categoryName: string;
  status: string;
  entries: ScheduleEntryDto[];
}

export interface PartnerFleetScheduleDto {
  windowStart: string;
  windowEnd: string;
  vehicles: VehicleScheduleItemDto[];
}

export interface PartnerProfileDto {
  publicId: string;
  businessName: string;
  legalName?: string;
  registrationNumber?: string;
  gstin?: string;
  pan?: string;
  verificationStatus: string;
  commissionRatePercentage: number;
  autoApprovalEnabled: boolean;
  documents: BusinessDocumentDto[];
}


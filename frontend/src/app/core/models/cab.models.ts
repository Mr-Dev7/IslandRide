export interface CabCategory {
  publicId: string;
  code: string;
  name: string;
  description: string;
  minSeatingCapacity: number;
  maxSeatingCapacity: number;
  luggageCapacity: number;
  displayOrder: number;
  isActive: boolean;
}

export interface CabVehicle {
  publicId: string;
  businessPublicId: string;
  businessTradeName: string;
  islandId: number;
  islandName: string;
  categoryCode: string;
  categoryName: string;
  title: string;
  make: string;
  model: string;
  modelYear: number;
  registrationNumber: string;
  color?: string;
  fuelType: string;
  acType: string;
  seatingCapacity: number;
  luggageCapacity: number;
  baseDailyRate: number;
  baseHourlyRate: number;
  includedKmPerDay: number;
  includedKmPerHour: number;
  extraKmRate: number;
  extraHourRate: number;
  driverAllowancePerDay: number;
  verificationStatus: string;
  status: string;
  primaryImageUrl?: string;
}

export interface CabDriver {
  publicId: string;
  businessPublicId: string;
  firstName: string;
  lastName: string;
  fullName: string;
  phone: string;
  licenseNumber: string;
  licenseExpiryDate: string;
  badgeNumber?: string;
  languagesSpoken?: string;
  verificationStatus: string;
  status: string;
}

export interface CabQuoteRequest {
  islandId: number;
  categoryCode: string;
  tripPurpose: string;
  durationType: string;
  pickupTime: string;
  returnTime: string;
  passengerCount: number;
  estimatedExtraKm: number;
}

export interface CabQuoteResponse {
  categoryCode: string;
  categoryName: string;
  baseHireAmount: number;
  durationRate: number;
  includedKm: number;
  estimatedExtraKm: number;
  extraKmRate: number;
  extraKmAmount: number;
  driverAllowance: number;
  applicableTaxes: number;
  platformCommission: number;
  totalAmount: number;
  currency: string;
}

export interface CreateCabBookingRequest {
  businessPublicId?: string;
  cabVehiclePublicId?: string;
  categoryCode: string;
  islandId: number;
  tripPurpose: string;
  durationType: string;
  pickupTime: string;
  returnTime: string;
  pickupLocationName: string;
  pickupAddress?: string;
  destinationName: string;
  dropAddress?: string;
  itineraryNotes?: string;
  passengerCount: number;
  luggageCount: number;
  customerName: string;
  customerPhone: string;
  customerEmail: string;
}

export interface CabBooking {
  publicId: string;
  bookingReference: string;
  categoryCode: string;
  categoryName: string;
  islandId: number;
  islandName: string;
  businessTradeName: string;
  vehicleTitle?: string;
  vehicleRegistrationNumber?: string;
  driverName?: string;
  driverPhone?: string;
  tripPurpose: string;
  durationType: string;
  pickupTime: string;
  returnTime: string;
  durationHours: number;
  durationDays: number;
  pickupLocationName: string;
  destinationName: string;
  itineraryNotes?: string;
  passengerCount: number;
  luggageCount: number;
  customerName: string;
  customerPhone: string;
  customerEmail: string;
  baseHireAmount: number;
  durationRate: number;
  driverAllowanceAmount: number;
  applicableTaxes: number;
  totalAmount: number;
  paymentStatus: string;
  tripStatus: string;
  createdAt: string;
}


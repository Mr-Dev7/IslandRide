export type RoleType =
  | 'ROLE_SUPER_ADMIN'
  | 'ROLE_OPERATIONS_ADMIN'
  | 'ROLE_FINANCE_ADMIN'
  | 'ROLE_SUPPORT_AGENT'
  | 'ROLE_PARTNER_OWNER'
  | 'ROLE_PARTNER_MANAGER'
  | 'ROLE_PARTNER_STAFF'
  | 'ROLE_TOURIST';

export interface UserDto {
  publicId: string;
  email: string;
  firstName: string;
  lastName: string;
  phone?: string;
  status: 'ACTIVE' | 'PENDING_VERIFICATION' | 'SUSPENDED' | 'LOCKED' | 'DISABLED';
  roles: RoleType[];
  businessId?: number;
  partnerVerificationStatus?: 'DRAFT' | 'UNDER_REVIEW' | 'APPROVED' | 'REJECTED' | 'SUSPENDED' | 'NOT_REGISTERED';
}

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
  user: UserDto;
}

export interface LoginRequest {
  email: string;
  password: string;
  loginMode?: 'TOURIST' | 'PARTNER' | 'ADMIN';
}

export interface GoogleAuthRequest {
  idToken: string;
  accountType: 'TOURIST' | 'PARTNER';
}

export interface SendOtpRequest {
  mobileNumber: string;
  countryCode?: string;
}

export interface SendOtpResponse {
  message: string;
  cooldownSeconds: number;
  expiresInSeconds: number;
  devOtp?: string;
}

export interface VerifyOtpRequest {
  mobileNumber: string;
  otp: string;
  countryCode?: string;
  accountType?: 'TOURIST' | 'PARTNER';
}

export interface PartnerApplyRequest {
  legalName: string;
  tradeName: string;
  gstin?: string;
  panNumber?: string;
  phone?: string;
  primaryIslandId?: number;
  serviceType?: string;
}

export interface AdminCreatePartnerRequest {
  ownerEmail: string;
  ownerFirstName: string;
  ownerLastName: string;
  ownerPhone: string;
  legalName: string;
  tradeName: string;
  gstin?: string;
  panNumber?: string;
  commissionRate?: number;
  autoVerify: boolean;
}

export interface RegisterRequest {
  email: string;
  password: string;
  firstName: string;
  lastName: string;
  phone?: string;
}

export interface PartnerRegisterRequest {
  email: string;
  password: string;
  firstName: string;
  lastName: string;
  phone: string;
  legalName: string;
  tradeName: string;
  gstin?: string;
  panNumber?: string;
  primaryIslandId?: number;
  serviceType?: string;
}

export interface BusinessDto {
  publicId: string;
  legalName: string;
  tradeName: string;
  gstin?: string;
  panNumber?: string;
  verificationStatus: 'DRAFT' | 'UNDER_REVIEW' | 'APPROVED' | 'REJECTED' | 'SUSPENDED';
  rejectionReason?: string;
  commissionRate: number;
  primaryIslandId?: number;
  primaryIslandName?: string;
  address?: string;
  contactPhone?: string;
  contactEmail?: string;
  description?: string;
  logoUrl?: string;
  bannerImageUrl?: string;
  active?: boolean;
  services?: string[];
}

export interface ForgotPasswordRequest {
  email: string;
}

export interface ResetPasswordRequest {
  token: string;
  newPassword: string;
}

export interface ChangePasswordRequest {
  oldPassword: string;
  newPassword: string;
}


export type UserRole = 'SUPER_ADMIN' | 'ORGANIZER' | 'ATTENDEE' | 'EVENT_STAFF';
export type UserStatus = 'ACTIVE' | 'SUSPENDED' | 'PENDING_VERIFICATION';
export type OrganizerApprovalStatus = 'PENDING' | 'APPROVED' | 'REJECTED';
export type EventStatus = 'DRAFT' | 'PENDING_APPROVAL' | 'PUBLISHED' | 'REJECTED' | 'CANCELLED' | 'COMPLETED';
export type TicketCategoryType = 'REGULAR' | 'VIP' | 'EARLY_BIRD' | 'STUDENT' | 'FREE';
export type BookingStatus = 'PENDING' | 'CONFIRMED' | 'EXPIRED' | 'CANCELLED' | 'REFUNDED';
export type PaymentProviderType = 'SANDBOX' | 'CHAPA' | 'TELEBIRR';
export type PaymentStatus = 'INITIALIZED' | 'PENDING' | 'SUCCEEDED' | 'FAILED' | 'REFUNDED' | 'PARTIALLY_REFUNDED';
export type IssuedTicketStatus = 'VALID' | 'USED' | 'CANCELLED' | 'REFUNDED';
export type CheckinResult = 'SUCCESS' | 'ALREADY_USED' | 'INVALID' | 'CANCELLED' | 'REFUNDED' | 'WRONG_EVENT' | 'UNAUTHORIZED';

export interface ApiResponse<T> {
  success: boolean;
  message: string;
  data: T;
  timestamp: string;
}

export interface PagedResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export interface FieldErrorDetail {
  field: string;
  message: string;
}

export interface ApiErrorResponse {
  success: boolean;
  status: number;
  error: string;
  message: string;
  path: string;
  timestamp: string;
  fieldErrors: FieldErrorDetail[];
}

export interface UserSummary {
  id: string;
  email: string;
  fullName: string;
  phone: string | null;
  role: UserRole;
  status: UserStatus;
  emailVerified: boolean;
  organizerApprovalStatus: OrganizerApprovalStatus | null;
  createdAt: string;
}

export interface OrganizerProfile {
  id: string;
  userId: string;
  userEmail: string;
  userFullName: string;
  organizationName: string;
  bio: string | null;
  websiteUrl: string | null;
  contactEmail: string | null;
  contactPhone: string | null;
  approvalStatus: OrganizerApprovalStatus;
  rejectionReason: string | null;
  reviewedAt: string | null;
  createdAt: string;
}

export interface AuthTokensResponse {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresInSeconds: number;
  user: UserSummary;
}

export interface RegisterResponse {
  userId: string;
  email: string;
  role: UserRole;
  status: UserStatus;
  emailVerificationRequired: boolean;
}

export interface Category {
  id: string;
  name: string;
  slug: string;
  description: string | null;
  iconName: string | null;
  active: boolean;
}

export interface Venue {
  id: string;
  name: string;
  addressLine: string;
  city: string;
  country: string;
  postalCode: string | null;
  latitude: number | null;
  longitude: number | null;
  capacity: number;
  timezone: string;
  createdBy: string | null;
}

export interface EventSummary {
  id: string;
  title: string;
  slug: string;
  coverImageUrl: string | null;
  startAt: string;
  endAt: string;
  registrationDeadline: string;
  timezone: string;
  status: EventStatus;
  featured: boolean;
  adminApproved: boolean;
  totalCapacity: number;
  currency: string;
  minTicketPrice: number | null;
  maxTicketPrice: number | null;
  category: Category;
  venue: Venue;
  organizerId: string;
  organizerName: string;
}

export interface EventDetail extends EventSummary {
  description: string;
  rejectionReason: string | null;
  publishedAt: string | null;
  createdAt: string;
}

export interface TicketType {
  id: string;
  eventId: string;
  categoryType: TicketCategoryType;
  name: string;
  description: string | null;
  price: number;
  currency: string;
  totalQuantity: number;
  availableQuantity: number;
  soldQuantity: number;
  saleStartAt: string;
  saleEndAt: string;
  maxPerOrder: number;
  active: boolean;
}

export interface BookingItem {
  id: string;
  ticketTypeId: string;
  ticketTypeName: string;
  quantity: number;
  unitPrice: number;
  subtotal: number;
  currency: string;
}

export interface BookingSummary {
  id: string;
  bookingReference: string;
  eventId: string;
  eventTitle: string;
  eventStartAt: string;
  status: BookingStatus;
  grossAmount: number;
  platformFeeAmount: number;
  netAmount: number;
  currency: string;
  expiresAt: string | null;
  confirmedAt: string | null;
  createdAt: string;
}

export interface BookingDetail {
  id: string;
  bookingReference: string;
  attendeeId: string;
  attendeeEmail: string;
  attendeeName: string;
  eventId: string;
  eventTitle: string;
  eventSlug: string;
  eventStartAt: string;
  eventTimezone: string;
  status: BookingStatus;
  grossAmount: number;
  platformFeeAmount: number;
  netAmount: number;
  currency: string;
  expiresAt: string | null;
  confirmedAt: string | null;
  cancelledAt: string | null;
  cancellationReason: string | null;
  items: BookingItem[];
  createdAt: string;
}

export interface Payment {
  id: string;
  bookingId: string;
  bookingReference: string;
  userId: string;
  provider: PaymentProviderType;
  paymentReference: string;
  providerReference: string | null;
  checkoutUrl: string | null;
  amount: number;
  platformFeeAmount: number;
  refundedAmount: number;
  currency: string;
  status: PaymentStatus;
  paidAt: string | null;
  failureReason: string | null;
  createdAt: string;
}

export interface PaymentTransaction {
  id: string;
  paymentId: string;
  transactionType: string;
  status: string;
  amount: number;
  currency: string;
  providerReference: string | null;
  gatewayMessage: string | null;
  createdAt: string;
}

export interface IssuedTicket {
  id: string;
  bookingId: string;
  bookingReference: string;
  eventId: string;
  eventTitle: string;
  eventStartAt: string;
  eventTimezone: string;
  venueName: string;
  venueCity: string;
  ticketTypeId: string;
  ticketTypeName: string;
  attendeeId: string;
  attendeeName: string;
  ticketSerial: string;
  qrPayload: string;
  status: IssuedTicketStatus;
  issuedAt: string;
  checkedInAt: string | null;
}

export interface StaffAssignment {
  id: string;
  eventId: string;
  staffUserId: string;
  staffEmail: string;
  staffFullName: string;
  active: boolean;
  createdAt: string;
}

export interface CheckinVerifyResponse {
  valid: boolean;
  result: CheckinResult;
  ticketSerial: string | null;
  ticketTypeName: string | null;
  attendeeName: string | null;
  checkedInAt: string | null;
  message: string;
}

export interface CheckinLog {
  id: string;
  eventId: string;
  issuedTicketId: string | null;
  ticketSerial: string | null;
  staffUserId: string;
  staffName: string;
  result: CheckinResult;
  notes: string | null;
  scannedAt: string;
}

export interface AttendanceStats {
  eventId: string;
  totalIssued: number;
  checkedInCount: number;
  remainingValid: number;
  checkInRatePercent: number;
}

export interface NotificationItem {
  id: string;
  notificationType: string;
  title: string;
  message: string;
  referenceType: string | null;
  referenceId: string | null;
  read: boolean;
  readAt: string | null;
  createdAt: string;
}

export interface ReviewItem {
  id: string;
  eventId: string;
  eventTitle: string;
  attendeeId: string;
  attendeeName: string;
  rating: number;
  comment: string | null;
  createdAt: string;
}

export interface OrganizerAnalytics {
  publishedEventsCount: number;
  totalEventsCount: number;
  totalBookingsCount: number;
  totalTicketsSold: number;
  totalCheckedIn: number;
  checkInRatePercent: number;
  grossSalesAmount: number;
  platformFeesAmount: number;
  refundedAmount: number;
  netRevenueAmount: number;
  currency: string;
  eventPerformance: {
    eventId: string;
    eventTitle: string;
    ticketsSold: number;
    checkedIn: number;
    grossSales: number;
    netRevenue: number;
  }[];
  ticketTypePerformance: {
    ticketTypeName: string;
    eventTitle: string;
    soldQuantity: number;
    totalQuantity: number;
    grossSales: number;
  }[];
}

export interface AdminAnalytics {
  totalUsers: number;
  totalOrganizers: number;
  totalAttendees: number;
  totalEvents: number;
  publishedEvents: number;
  totalTransactions: number;
  grossPlatformVolume: number;
  platformFeeRevenue: number;
  totalRefunded: number;
  netPlatformVolume: number;
  currency: string;
  popularCategories: {
    categoryId: string;
    categoryName: string;
    eventCount: number;
    ticketsSold: number;
  }[];
}

export interface PlatformSetting {
  id: string;
  settingKey: string;
  settingValue: string;
  description: string | null;
  updatedAt: string;
}

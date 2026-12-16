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
  accessToken: string | null;
  refreshToken: string | null;
  tokenType: string | null;
  expiresInSeconds: number;
  user: UserSummary | null;
  twoFactorRequired?: boolean;
  challengeToken?: string | null;
  twoFactorMethod?: string | null;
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
  promoCode?: string | null;
  discountAmount?: number;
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
  promoCode?: string | null;
  discountAmount?: number;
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

export interface BookmarkStatus {
  eventId: string;
  bookmarked: boolean;
  totalBookmarks: number;
}

export interface WaitlistEntry {
  id: string;
  eventId: string;
  eventTitle: string;
  ticketTypeId: string;
  ticketTypeName: string;
  userId: string;
  userName: string;
  userEmail: string;
  notifiedAt: string | null;
  createdAt: string;
}

export interface OrganizerFollowStats {
  organizerId: string;
  organizerName: string;
  followersCount: number;
  following: boolean;
}

export interface PublicOrganizerProfile {
  organizerId: string;
  organizationName: string;
  bio: string | null;
  websiteUrl: string | null;
  contactEmail: string | null;
  verifiedOrganizer: boolean;
  followersCount: number;
  following: boolean;
  averageRating: number;
  publishedEvents: EventSummary[];
}

export type PromoDiscountType = 'PERCENTAGE' | 'FIXED';

export interface PromoCode {
  id: string;
  eventId: string;
  code: string;
  discountType: PromoDiscountType;
  discountValue: number;
  maxUses: number;
  usedCount: number;
  validUntil: string | null;
  active: boolean;
  createdAt: string;
}

export interface PromoValidation {
  valid: boolean;
  code: string;
  discountType: PromoDiscountType | null;
  discountValue: number | null;
  estimatedDiscount: number;
  message: string;
}

export interface EventSession {
  id: string;
  eventId: string;
  title: string;
  speakerName: string | null;
  roomOrStage: string | null;
  description: string | null;
  startAt: string;
  endAt: string;
}

export interface EventFaq {
  id: string;
  eventId: string;
  question: string;
  answer: string;
  sortOrder: number;
}

export interface EventAnnouncement {
  id: string;
  eventId: string;
  authorName: string;
  title: string;
  message: string;
  createdAt: string;
}

export interface TicketTransferResult {
  ticketId: string;
  previousSerial: string;
  newSerial: string;
  recipientEmail: string;
  recipientName: string;
  transferredAt: string;
}

export interface TierAttendanceBreakdown {
  ticketTypeName: string;
  totalIssued: number;
  checkedInCount: number;
  validRemainingCount: number;
  attendanceRatePercent: number;
}

export interface AttendanceRecord {
  ticketId: string;
  ticketSerial: string;
  attendeeName: string;
  attendeeEmail: string;
  ticketTypeName: string;
  status: IssuedTicketStatus;
  issuedAt: string;
  checkedInAt: string | null;
  checkedInByName: string | null;
}

export interface AttendanceSheet {
  eventId: string;
  eventTitle: string;
  eventSlug: string;
  eventTimezone: string;
  generatedAt: string;
  summary: AttendanceStats;
  tierBreakdown: TierAttendanceBreakdown[];
  records: AttendanceRecord[];
}

export interface PlatformActivityItem {
  category: string;
  title: string;
  detail: string;
  timestamp: string;
}

export interface AccountSettings {
  fullName: string;
  email?: string;
  role?: UserRole;
  phone: string | null;
  bio: string | null;
  jobTitle: string | null;
  companyName: string | null;
  avatarUrl: string | null;
  websiteUrl: string | null;
  city: string | null;
  country: string | null;
  preferredLanguage: string;
  preferredTimezone: string;
  preferredCurrency: string;
  dateFormat: string;
  themePreference: string;
  compactUi: boolean;
  notifyOnLogin: boolean;
  securityAlertsEnabled: boolean;
  emailNotificationsEnabled: boolean;
  inAppNotificationsEnabled: boolean;
  bookingEmailsEnabled: boolean;
  reminderEmailsEnabled: boolean;
  reminderHoursBefore: number;
  marketingEmailsEnabled: boolean;
  weeklyDigestEnabled: boolean;
  profileVisibleToPublic: boolean;
  showAttendancePublicly: boolean;
  ticketDeliveryFormat: string;
  autoAddToCalendar: boolean;
  receiptCompanyName: string | null;
  receiptTaxId: string | null;
  twoFactorEnabled: boolean;
  twoFactorMethod: string;
  organizationName: string | null;
  organizationBio: string | null;
  organizationContactEmail: string | null;
  organizationContactPhone: string | null;
}

export interface ActiveSession {
  id: string;
  familyId: string;
  ipAddress: string | null;
  userAgent: string | null;
  createdAt: string;
  expiresAt: string;
}

export interface TwoFactorSetup {
  twoFactorEnabled: boolean;
  method: string;
  secret: string;
  otpauthUri: string;
}

export type ContactMessageStatus = 'OPEN' | 'IN_PROGRESS' | 'RESOLVED';

export interface ContactMessage {
  id: string;
  senderName: string;
  senderEmail: string;
  subject: string;
  category: string;
  message: string;
  status: ContactMessageStatus;
  adminReply: string | null;
  repliedAt: string | null;
  createdAt: string;
}

export interface MediaUploadResult {
  id: string;
  url: string;
  filename: string;
  contentType: string;
  sizeBytes: number;
}

export interface BroadcastMessage {
  id: string;
  senderName: string;
  senderRole: string;
  eventId: string | null;
  targetMode: string;
  targetSummary: string;
  subject: string;
  body: string;
  recipientCount: number;
  emailedCount: number;
  createdAt: string;
}

export interface EventExpense {
  id: string;
  eventId: string;
  title: string;
  category: string;
  amount: number;
  currency: string;
  notes: string | null;
  incurredAt: string;
}

export interface EventBudgetSummary {
  netTicketRevenue: number;
  totalExpenses: number;
  netProfit: number;
  currency: string;
  expenses: EventExpense[];
}

export interface EventEngagementSummary {
  eventId: string;
  likesCount: number;
  likedByMe: boolean;
  commentsCount: number;
  sharesCount: number;
  savesCount: number;
  savedByMe: boolean;
}

export interface EventComment {
  id: string;
  eventId: string;
  parentCommentId: string | null;
  authorId: string;
  authorName: string;
  authorRole: string;
  organizerAuthor: boolean;
  content: string;
  edited: boolean;
  createdAt: string;
  updatedAt: string;
  replies: EventComment[];
}

export interface ChatConversation {
  id: string;
  organizerId: string;
  organizerName: string;
  participantId: string;
  participantName: string;
  participantRole: string;
  otherPartyId: string;
  otherPartyName: string;
  otherPartyRole: string;
  eventId: string | null;
  eventTitle: string | null;
  subject: string | null;
  lastMessagePreview: string | null;
  lastMessageAt: string;
  unreadCount: number;
}

export interface ChatMessage {
  id: string;
  conversationId: string;
  senderId: string;
  senderName: string;
  senderRole: string;
  sentByMe: boolean;
  content: string;
  read: boolean;
  readAt: string | null;
  createdAt: string;
}

export interface ChatUnreadCount {
  unreadMessages: number;
  unreadConversations: number;
}

export interface ChatContact {
  userId: string;
  fullName: string;
  role: string;
  organizationName: string | null;
  contextLabel: string | null;
  suggestedEventId: string | null;
}

export type PayoutStatus = 'PENDING' | 'APPROVED' | 'PAID' | 'REJECTED';

export interface PayoutRequestItem {
  id: string;
  organizerId: string;
  organizerName: string;
  organizerEmail: string;
  amount: number;
  currency: string;
  payoutMethod: string;
  accountDetails: string;
  status: PayoutStatus;
  referenceCode: string | null;
  adminNotes: string | null;
  reviewedAt: string | null;
  createdAt: string;
}

export interface OrganizerPayoutSummary {
  netEarnings: number;
  pendingOrApprovedPayouts: number;
  paidPayouts: number;
  availableToWithdraw: number;
  currency: string;
  requests: PagedResponse<PayoutRequestItem>;
}

export interface AuditLogItem {
  id: string;
  actorId: string | null;
  actorEmail: string;
  actorRole: string;
  action: string;
  resourceType: string;
  resourceId: string | null;
  summary: string;
  ipAddress: string | null;
  createdAt: string;
}

export interface EventEnterpriseMetaSummary {
  eventId: string;
  eventFormat: string;
  eventLanguage: string;
  viewsCount: number;
}

export interface EventSponsor {
  id: string;
  eventId: string;
  name: string;
  tier: string;
  logoUrl: string | null;
  websiteUrl: string | null;
  tagline: string | null;
  sortOrder: number;
}

export interface EventPollOption {
  id: string;
  label: string;
  votesCount: number;
  percentage: number;
}

export interface EventPoll {
  id: string;
  eventId: string;
  question: string;
  active: boolean;
  totalVotes: number;
  myVotedOptionId: string | null;
  createdAt: string;
  options: EventPollOption[];
}

export interface EventResource {
  id: string;
  eventId: string;
  title: string;
  description: string | null;
  resourceType: string;
  resourceUrl: string | null;
  attendeeOnly: boolean;
  accessible: boolean;
  createdAt: string;
}

export interface EventNetworkingProfile {
  id: string;
  eventId: string;
  userId: string;
  fullName: string;
  role: string;
  headline: string;
  company: string | null;
  linkedinUrl: string | null;
  interests: string | null;
  lookingFor: string | null;
}

export interface EventEnterpriseDetail {
  eventId: string;
  eventFormat: string;
  streamPlatform: string | null;
  streamUrl: string | null;
  hasStreamAccess: boolean;
  eventLanguage: string;
  ageRestriction: string;
  dressCode: string | null;
  tags: string[];
  refundPolicy: string | null;
  accessibilityNotes: string | null;
  viewsCount: number;
  sponsors: EventSponsor[];
  polls: EventPoll[];
  resources: EventResource[];
  networkingProfiles: EventNetworkingProfile[];
}

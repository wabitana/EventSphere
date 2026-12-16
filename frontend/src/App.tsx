import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import {
  BarChart3,
  Bell,
  Bookmark,
  CalendarDays,
  CreditCard,
  FileCheck2,
  LayoutDashboard,
  Mail,
  MessageCircle,
  MessageSquare,
  PlusCircle,
  QrCode,
  Receipt,
  Settings,
  ShieldCheck,
  Sliders,
  Star,
  Tag,
  Ticket,
  User,
  Users,
  Wallet,
} from 'lucide-react';
import { AuthProvider } from './context/AuthContext';
import { PreferencesProvider } from './context/PreferencesContext';
import { RequireAuth, RequireRole } from './components/auth/RouteGuards';
import { PublicLayout } from './components/layout/PublicLayout';
import { PortalLayout, type PortalNavItem } from './components/layout/PortalLayout';

import { HomePage } from './pages/public/HomePage';
import { DiscoverEventsPage } from './pages/public/DiscoverEventsPage';
import { EventDetailsPage } from './pages/public/EventDetailsPage';
import { CategoriesPage } from './pages/public/CategoriesPage';
import { AboutPage } from './pages/public/AboutPage';
import { ContactPage } from './pages/public/ContactPage';
import { SandboxCheckoutPage } from './pages/public/SandboxCheckoutPage';
import { PublicOrganizerProfilePage } from './pages/public/PublicOrganizerProfilePage';

import { LoginPage } from './pages/auth/LoginPage';
import { RegisterPage } from './pages/auth/RegisterPage';
import { VerifyEmailPage } from './pages/auth/VerifyEmailPage';
import { ForgotPasswordPage } from './pages/auth/ForgotPasswordPage';
import { ResetPasswordPage } from './pages/auth/ResetPasswordPage';

import { AttendeeDashboardPage } from './pages/attendee/AttendeeDashboardPage';
import { MyBookingsPage } from './pages/attendee/MyBookingsPage';
import { MyTicketsPage } from './pages/attendee/MyTicketsPage';
import { ProfilePage } from './pages/attendee/ProfilePage';
import { NotificationsPage } from './pages/attendee/NotificationsPage';
import { ReviewsPage } from './pages/attendee/ReviewsPage';
import { SavedEventsPage } from './pages/attendee/SavedEventsPage';

import { OrganizerDashboardPage } from './pages/organizer/OrganizerDashboardPage';
import { CreateEventPage } from './pages/organizer/CreateEventPage';
import { ManageEventsPage } from './pages/organizer/ManageEventsPage';
import { TicketManagementPage } from './pages/organizer/TicketManagementPage';
import { EventBookingsPage } from './pages/organizer/EventBookingsPage';
import { EventAttendeesPage } from './pages/organizer/EventAttendeesPage';
import { StaffManagementPage } from './pages/organizer/StaffManagementPage';
import { SalesAnalyticsPage } from './pages/organizer/SalesAnalyticsPage';
import { EventAttendancePage } from './pages/organizer/EventAttendancePage';
import { OrganizerEventExtrasPage } from './pages/organizer/OrganizerEventExtrasPage';
import { EditEventPage } from './pages/organizer/EditEventPage';
import { OrganizerNotificationsPage } from './pages/organizer/OrganizerNotificationsPage';
import { EventFinancePage } from './pages/organizer/EventFinancePage';
import { OrganizerPayoutsPage } from './pages/organizer/OrganizerPayoutsPage';

import { AccountSettingsPage } from './pages/shared/AccountSettingsPage';
import { MessagesPage } from './pages/shared/MessagesPage';

import { AssignedEventsPage } from './pages/staff/AssignedEventsPage';
import { QrScannerPage } from './pages/staff/QrScannerPage';
import { CheckinHistoryPage } from './pages/staff/CheckinHistoryPage';

import { AdminDashboardPage } from './pages/admin/AdminDashboardPage';
import { UserManagementPage } from './pages/admin/UserManagementPage';
import { OrganizerApprovalPage } from './pages/admin/OrganizerApprovalPage';
import { EventModerationPage } from './pages/admin/EventModerationPage';
import { AdminCategoriesPage } from './pages/admin/AdminCategoriesPage';
import { TransactionsPage } from './pages/admin/TransactionsPage';
import { ReportsPage } from './pages/admin/ReportsPage';
import { SystemSettingsPage } from './pages/admin/SystemSettingsPage';
import { AdminBookingsPage } from './pages/admin/AdminBookingsPage';
import { AdminBroadcastPage } from './pages/admin/AdminBroadcastPage';
import { AdminContactInboxPage } from './pages/admin/AdminContactInboxPage';
import { AdminPayoutsPage } from './pages/admin/AdminPayoutsPage';
import { AuditLogsPage } from './pages/admin/AuditLogsPage';

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 30_000,
      refetchOnWindowFocus: false,
    },
  },
});

const attendeeNav: PortalNavItem[] = [
  { to: '/attendee', label: 'Dashboard', icon: <LayoutDashboard className="h-4 w-4" />, end: true },
  { to: '/attendee/bookings', label: 'My Bookings', icon: <Receipt className="h-4 w-4" /> },
  { to: '/attendee/tickets', label: 'My Tickets', icon: <Ticket className="h-4 w-4" /> },
  { to: '/attendee/saved', label: 'Saved Events', icon: <Bookmark className="h-4 w-4" /> },
  { to: '/attendee/messages', label: 'Messages', icon: <MessageCircle className="h-4 w-4" /> },
  { to: '/attendee/notifications', label: 'Notifications', icon: <Bell className="h-4 w-4" /> },
  { to: '/attendee/reviews', label: 'Reviews', icon: <Star className="h-4 w-4" /> },
  { to: '/attendee/profile', label: 'Profile', icon: <User className="h-4 w-4" /> },
  { to: '/attendee/settings', label: 'Account Settings & 2FA', icon: <Sliders className="h-4 w-4" /> },
];

const organizerNav: PortalNavItem[] = [
  { to: '/organizer', label: 'Dashboard', icon: <LayoutDashboard className="h-4 w-4" />, end: true },
  { to: '/organizer/events/new', label: 'Create Event', icon: <PlusCircle className="h-4 w-4" /> },
  { to: '/organizer/events', label: 'Manage Events', icon: <CalendarDays className="h-4 w-4" />, end: true },
  { to: '/organizer/messages', label: 'Messages', icon: <MessageCircle className="h-4 w-4" /> },
  { to: '/organizer/notifications', label: 'Send Emails', icon: <Mail className="h-4 w-4" /> },
  { to: '/organizer/analytics', label: 'Sales Analytics', icon: <BarChart3 className="h-4 w-4" /> },
  { to: '/organizer/payouts', label: 'Payouts', icon: <Wallet className="h-4 w-4" /> },
  { to: '/organizer/profile', label: 'Profile', icon: <User className="h-4 w-4" /> },
  { to: '/organizer/settings', label: 'Account Settings & 2FA', icon: <Sliders className="h-4 w-4" /> },
];

const staffNav: PortalNavItem[] = [
  { to: '/staff', label: 'Assigned Events', icon: <QrCode className="h-4 w-4" />, end: true },
  { to: '/staff/messages', label: 'Messages', icon: <MessageCircle className="h-4 w-4" /> },
  { to: '/staff/profile', label: 'Profile', icon: <User className="h-4 w-4" /> },
  { to: '/staff/settings', label: 'Account Settings & 2FA', icon: <Sliders className="h-4 w-4" /> },
];

const adminNav: PortalNavItem[] = [
  { to: '/admin', label: 'Platform Dashboard', icon: <LayoutDashboard className="h-4 w-4" />, end: true },
  { to: '/admin/users', label: 'User Management', icon: <Users className="h-4 w-4" /> },
  { to: '/admin/organizers', label: 'Organizer Approval', icon: <ShieldCheck className="h-4 w-4" /> },
  { to: '/admin/events', label: 'Event Moderation', icon: <CalendarDays className="h-4 w-4" /> },
  { to: '/admin/bookings', label: 'Bookings', icon: <Receipt className="h-4 w-4" /> },
  { to: '/admin/categories', label: 'Categories', icon: <Tag className="h-4 w-4" /> },
  { to: '/admin/messages', label: 'Messages', icon: <MessageCircle className="h-4 w-4" /> },
  { to: '/admin/notifications', label: 'Send Emails', icon: <Mail className="h-4 w-4" /> },
  { to: '/admin/inquiries', label: 'Support Inquiries', icon: <MessageSquare className="h-4 w-4" /> },
  { to: '/admin/transactions', label: 'Transactions', icon: <CreditCard className="h-4 w-4" /> },
  { to: '/admin/payouts', label: 'Payouts', icon: <Wallet className="h-4 w-4" /> },
  { to: '/admin/reports', label: 'Reports', icon: <BarChart3 className="h-4 w-4" /> },
  { to: '/admin/audit-logs', label: 'Audit Trail', icon: <FileCheck2 className="h-4 w-4" /> },
  { to: '/admin/settings', label: 'System Settings', icon: <Settings className="h-4 w-4" /> },
  { to: '/admin/account', label: 'Account Settings & 2FA', icon: <Sliders className="h-4 w-4" /> },
];

export function AppRoutes() {
  return (
    <Routes>
      <Route element={<PublicLayout />}>
        <Route path="/" element={<HomePage />} />
        <Route path="/events" element={<DiscoverEventsPage />} />
        <Route path="/events/:id" element={<EventDetailsPage />} />
        <Route path="/categories" element={<CategoriesPage />} />
        <Route path="/about" element={<AboutPage />} />
        <Route path="/contact" element={<ContactPage />} />
        <Route path="/organizers/:organizerId" element={<PublicOrganizerProfilePage />} />
        <Route path="/login" element={<LoginPage />} />
        <Route path="/register" element={<RegisterPage />} />
        <Route path="/verify-email" element={<VerifyEmailPage />} />
        <Route path="/forgot-password" element={<ForgotPasswordPage />} />
        <Route path="/reset-password" element={<ResetPasswordPage />} />
        <Route element={<RequireAuth />}>
          <Route path="/checkout/sandbox" element={<SandboxCheckoutPage />} />
        </Route>
      </Route>

      <Route element={<RequireAuth />}>
        <Route element={<RequireRole allowedRoles={['ATTENDEE']} />}>
          <Route element={<PortalLayout portalTitle="Attendee Portal" navItems={attendeeNav} />}>
            <Route path="/attendee" element={<AttendeeDashboardPage />} />
            <Route path="/attendee/bookings" element={<MyBookingsPage />} />
            <Route path="/attendee/tickets" element={<MyTicketsPage />} />
            <Route path="/attendee/saved" element={<SavedEventsPage />} />
            <Route path="/attendee/messages" element={<MessagesPage />} />
            <Route path="/attendee/notifications" element={<NotificationsPage />} />
            <Route path="/attendee/reviews" element={<ReviewsPage />} />
            <Route path="/attendee/profile" element={<ProfilePage />} />
            <Route path="/attendee/settings" element={<AccountSettingsPage />} />
          </Route>
        </Route>

        <Route element={<RequireRole allowedRoles={['ORGANIZER']} />}>
          <Route element={<PortalLayout portalTitle="Organizer Portal" navItems={organizerNav} />}>
            <Route path="/organizer" element={<OrganizerDashboardPage />} />
            <Route path="/organizer/events/new" element={<CreateEventPage />} />
            <Route path="/organizer/events" element={<ManageEventsPage />} />
            <Route path="/organizer/events/:eventId/edit" element={<EditEventPage />} />
            <Route path="/organizer/events/:eventId/tickets" element={<TicketManagementPage />} />
            <Route path="/organizer/events/:eventId/bookings" element={<EventBookingsPage />} />
            <Route path="/organizer/events/:eventId/attendees" element={<EventAttendeesPage />} />
            <Route path="/organizer/events/:eventId/staff" element={<StaffManagementPage />} />
            <Route path="/organizer/events/:eventId/attendance" element={<EventAttendancePage />} />
            <Route path="/organizer/events/:eventId/extras" element={<OrganizerEventExtrasPage />} />
            <Route path="/organizer/events/:eventId/finance" element={<EventFinancePage />} />
            <Route path="/organizer/messages" element={<MessagesPage />} />
            <Route path="/organizer/notifications" element={<OrganizerNotificationsPage />} />
            <Route path="/organizer/analytics" element={<SalesAnalyticsPage />} />
            <Route path="/organizer/payouts" element={<OrganizerPayoutsPage />} />
            <Route path="/organizer/profile" element={<ProfilePage />} />
            <Route path="/organizer/settings" element={<AccountSettingsPage />} />
          </Route>
        </Route>

        <Route element={<RequireRole allowedRoles={['EVENT_STAFF', 'ORGANIZER']} />}>
          <Route element={<PortalLayout portalTitle="Event Staff Portal" navItems={staffNav} />}>
            <Route path="/staff" element={<AssignedEventsPage />} />
            <Route path="/staff/events/:eventId/scanner" element={<QrScannerPage />} />
            <Route path="/staff/events/:eventId/history" element={<CheckinHistoryPage />} />
            <Route path="/staff/messages" element={<MessagesPage />} />
            <Route path="/staff/profile" element={<ProfilePage />} />
            <Route path="/staff/settings" element={<AccountSettingsPage />} />
          </Route>
        </Route>

        <Route element={<RequireRole allowedRoles={['SUPER_ADMIN']} />}>
          <Route element={<PortalLayout portalTitle="Super Admin Portal" navItems={adminNav} />}>
            <Route path="/admin" element={<AdminDashboardPage />} />
            <Route path="/admin/users" element={<UserManagementPage />} />
            <Route path="/admin/organizers" element={<OrganizerApprovalPage />} />
            <Route path="/admin/events" element={<EventModerationPage />} />
            <Route path="/admin/bookings" element={<AdminBookingsPage />} />
            <Route path="/admin/categories" element={<AdminCategoriesPage />} />
            <Route path="/admin/messages" element={<MessagesPage />} />
            <Route path="/admin/notifications" element={<AdminBroadcastPage />} />
            <Route path="/admin/inquiries" element={<AdminContactInboxPage />} />
            <Route path="/admin/transactions" element={<TransactionsPage />} />
            <Route path="/admin/payouts" element={<AdminPayoutsPage />} />
            <Route path="/admin/reports" element={<ReportsPage />} />
            <Route path="/admin/audit-logs" element={<AuditLogsPage />} />
            <Route path="/admin/settings" element={<SystemSettingsPage />} />
            <Route path="/admin/account" element={<AccountSettingsPage />} />
          </Route>
        </Route>
      </Route>

      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}

export default function App() {
  return (
    <PreferencesProvider>
      <QueryClientProvider client={queryClient}>
        <AuthProvider>
          <BrowserRouter>
            <AppRoutes />
          </BrowserRouter>
        </AuthProvider>
      </QueryClientProvider>
    </PreferencesProvider>
  );
}

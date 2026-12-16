import { Navigate, Outlet, useLocation } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import type { UserRole } from '../../types/api';
import { LoadingState } from '../ui/Feedback';

export function portalHomeForRole(role: UserRole): string {
  switch (role) {
    case 'SUPER_ADMIN':
      return '/admin';
    case 'ORGANIZER':
      return '/organizer';
    case 'EVENT_STAFF':
      return '/staff';
    case 'ATTENDEE':
    default:
      return '/attendee';
  }
}

export function messagesHomeForRole(role: UserRole): string {
  switch (role) {
    case 'SUPER_ADMIN':
      return '/admin/messages';
    case 'ORGANIZER':
      return '/organizer/messages';
    case 'EVENT_STAFF':
      return '/staff/messages';
    case 'ATTENDEE':
    default:
      return '/attendee/messages';
  }
}

export function resolvePostLoginDestination(role: UserRole, from?: string | null): string {
  const defaultHome = portalHomeForRole(role);
  if (!from || !from.startsWith('/')) {
    return defaultHome;
  }
  if (
    from.startsWith('/login') ||
    from.startsWith('/register') ||
    from.startsWith('/forgot-password') ||
    from.startsWith('/reset-password') ||
    from.startsWith('/verify-email')
  ) {
    return defaultHome;
  }
  if (from.startsWith('/admin') && role !== 'SUPER_ADMIN') {
    return defaultHome;
  }
  if (from.startsWith('/organizer') && role !== 'ORGANIZER') {
    return defaultHome;
  }
  if (from.startsWith('/staff') && role !== 'EVENT_STAFF' && role !== 'ORGANIZER') {
    return defaultHome;
  }
  if (from.startsWith('/attendee') && role !== 'ATTENDEE') {
    return defaultHome;
  }
  return from;
}

export function RequireAuth() {
  const { isAuthenticated, isLoading, isLoggingOut } = useAuth();
  const location = useLocation();

  if (isLoading) {
    return <LoadingState label="Restoring session..." />;
  }
  if (!isAuthenticated) {
    if (isLoggingOut) {
      return <Navigate to="/login" replace />;
    }
    return <Navigate to="/login" state={{ from: location.pathname + location.search }} replace />;
  }
  return <Outlet />;
}

export function RequireRole({ allowedRoles }: { allowedRoles: UserRole[] }) {
  const { user, isLoading, isLoggingOut } = useAuth();
  const location = useLocation();

  if (isLoading) {
    return <LoadingState label="Checking permissions..." />;
  }
  if (!user) {
    if (isLoggingOut) {
      return <Navigate to="/login" replace />;
    }
    return <Navigate to="/login" state={{ from: location.pathname + location.search }} replace />;
  }
  if (!allowedRoles.includes(user.role)) {
    return <Navigate to={portalHomeForRole(user.role)} replace />;
  }
  return <Outlet />;
}

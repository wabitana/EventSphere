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

export function RequireAuth() {
  const { isAuthenticated, isLoading } = useAuth();
  const location = useLocation();

  if (isLoading) {
    return <LoadingState label="Restoring session..." />;
  }
  if (!isAuthenticated) {
    return <Navigate to="/login" state={{ from: location.pathname + location.search }} replace />;
  }
  return <Outlet />;
}

export function RequireRole({ allowedRoles }: { allowedRoles: UserRole[] }) {
  const { user, isLoading } = useAuth();
  const location = useLocation();

  if (isLoading) {
    return <LoadingState label="Checking permissions..." />;
  }
  if (!user) {
    return <Navigate to="/login" state={{ from: location.pathname }} replace />;
  }
  if (!allowedRoles.includes(user.role)) {
    return <Navigate to={portalHomeForRole(user.role)} replace />;
  }
  return <Outlet />;
}

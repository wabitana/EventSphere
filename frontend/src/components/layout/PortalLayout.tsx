import { useEffect, useState, type ReactNode } from 'react';
import { Link, NavLink, Outlet, useNavigate } from 'react-router-dom';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { BadgeCheck, LogOut, Menu, Search, Ticket, X } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import { apiClient } from '../../lib/apiClient';
import { subscribeStompTopic } from '../../lib/stompClient';
import type { AccountSettings, ApiResponse, ChatUnreadCount, UserRole } from '../../types/api';
import { CommandPalette } from '../search/CommandPalette';
import { InternationalToolbar } from '../ui/InternationalToolbar';

function getInitials(name?: string | null): string {
  if (!name) return 'ES';
  const parts = name.trim().split(/\s+/);
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
  return `${parts[0][0]}${parts[parts.length - 1][0]}`.toUpperCase();
}

function getPortalTheme(role?: UserRole) {
  switch (role) {
    case 'SUPER_ADMIN':
      return {
        avatar: 'from-violet-600 via-indigo-600 to-purple-700',
        pill: 'bg-violet-50 text-violet-700 ring-violet-200/80',
        cardBg: 'from-violet-50/70 via-white to-indigo-50/50',
      };
    case 'ORGANIZER':
      return {
        avatar: 'from-indigo-600 via-blue-600 to-indigo-700',
        pill: 'bg-indigo-50 text-indigo-700 ring-indigo-200/80',
        cardBg: 'from-indigo-50/70 via-white to-sky-50/50',
      };
    case 'EVENT_STAFF':
      return {
        avatar: 'from-emerald-600 via-teal-600 to-cyan-700',
        pill: 'bg-emerald-50 text-emerald-700 ring-emerald-200/80',
        cardBg: 'from-emerald-50/70 via-white to-teal-50/50',
      };
    case 'ATTENDEE':
    default:
      return {
        avatar: 'from-sky-600 via-indigo-600 to-blue-700',
        pill: 'bg-sky-50 text-sky-700 ring-sky-200/80',
        cardBg: 'from-sky-50/70 via-white to-indigo-50/50',
      };
  }
}

export interface PortalNavItem {
  to: string;
  label: string;
  icon: ReactNode;
  end?: boolean;
}

export function PortalLayout({
  portalTitle,
  navItems,
}: {
  portalTitle: string;
  navItems: PortalNavItem[];
}) {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const [paletteOpen, setPaletteOpen] = useState(false);

  const unreadQuery = useQuery({
    queryKey: ['chat', 'unread-count', user?.id],
    enabled: Boolean(user?.id),
    refetchInterval: 15000,
    queryFn: async () => (await apiClient.get<ApiResponse<ChatUnreadCount>>('/chat/unread-count')).data.data,
  });

  const accountQuery = useQuery({
    queryKey: ['account', 'settings', user?.id],
    enabled: Boolean(user?.id),
    staleTime: 60_000,
    queryFn: async () => (await apiClient.get<ApiResponse<AccountSettings>>('/account/settings')).data.data,
  });

  const theme = getPortalTheme(user?.role);
  const avatarUrl = accountQuery.data?.avatarUrl;

  useEffect(() => {
    if (!user?.id) return;
    return subscribeStompTopic(`/topic/chat/user/${user.id}`, () => {
      void queryClient.invalidateQueries({ queryKey: ['chat', 'unread-count'] });
      void queryClient.invalidateQueries({ queryKey: ['chat', 'conversations'] });
    });
  }, [user?.id, queryClient]);

  const unreadCount = unreadQuery.data?.unreadMessages ?? 0;

  const handleLogout = async () => {
    await logout();
    navigate('/login', { replace: true, state: null });
  };

  return (
    <div className="flex min-h-screen bg-slate-50">
      {sidebarOpen && (
        <div
          className="fixed inset-0 z-30 bg-slate-900/40 lg:hidden"
          onClick={() => setSidebarOpen(false)}
        />
      )}

      <aside
        className={`fixed inset-y-0 left-0 z-40 flex w-64 flex-col border-r border-slate-200 bg-white transition-transform lg:static lg:translate-x-0 ${
          sidebarOpen ? 'translate-x-0' : '-translate-x-full'
        }`}
      >
        <div className="flex items-center justify-between border-b border-slate-200 px-5 py-4">
          <Link to="/" className="flex items-center gap-2 font-bold text-slate-900">
            <span className="flex h-8 w-8 items-center justify-center rounded-lg bg-indigo-600 text-white">
              <Ticket className="h-4 w-4" />
            </span>
            <span>EventSphere</span>
          </Link>
          <button
            type="button"
            className="rounded p-1 text-slate-500 lg:hidden"
            onClick={() => setSidebarOpen(false)}
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <div className="border-b border-slate-100 p-3.5">
          <div className={`rounded-2xl border border-slate-200/80 bg-gradient-to-br ${theme.cardBg} p-3.5 shadow-2xs`}>
            <div className="flex items-center justify-between gap-2">
              <span
                className={`inline-flex items-center rounded-full px-2.5 py-0.5 text-[10px] font-bold uppercase tracking-wider ring-1 ${theme.pill}`}
              >
                {portalTitle}
              </span>
              {user?.emailVerified && (
                <span title="Verified account" className="text-emerald-600">
                  <BadgeCheck className="h-4 w-4" />
                </span>
              )}
            </div>

            <div className="mt-3 flex items-center gap-3">
              <div className="relative shrink-0">
                {avatarUrl ? (
                  <img
                    src={avatarUrl}
                    alt={user?.fullName || 'User avatar'}
                    className="h-10 w-10 rounded-full object-cover ring-2 ring-white shadow-xs"
                  />
                ) : (
                  <div
                    className={`flex h-10 w-10 items-center justify-center rounded-full bg-gradient-to-br ${theme.avatar} text-xs font-bold text-white ring-2 ring-white shadow-xs`}
                  >
                    {getInitials(user?.fullName)}
                  </div>
                )}
                <span
                  title="Online"
                  className="absolute bottom-0 right-0 h-2.5 w-2.5 rounded-full bg-emerald-500 ring-2 ring-white"
                />
              </div>

              <div className="min-w-0 flex-1">
                <p className="truncate text-sm font-bold text-slate-900">{user?.fullName}</p>
                <p className="truncate text-xs text-slate-500">{user?.email}</p>
              </div>
            </div>
          </div>
        </div>

        <nav className="flex-1 space-y-1 overflow-y-auto px-3 py-4">
          {navItems.map((item) => (
            <NavLink
              key={item.to}
              to={item.to}
              end={item.end}
              onClick={() => setSidebarOpen(false)}
              className={({ isActive }) =>
                `flex items-center gap-2.5 rounded-lg px-3 py-2 text-sm font-medium transition ${
                  isActive
                    ? 'bg-indigo-50 text-indigo-700'
                    : 'text-slate-600 hover:bg-slate-100 hover:text-slate-900'
                }`
              }
            >
              {item.icon}
              <span className="flex-1">{item.label}</span>
              {item.to.endsWith('/messages') && unreadCount > 0 && (
                <span className="inline-flex min-w-5 items-center justify-center rounded-full bg-indigo-600 px-1.5 py-0.5 text-[10px] font-bold text-white">
                  {unreadCount}
                </span>
              )}
            </NavLink>
          ))}
        </nav>

        <div className="border-t border-slate-200 p-3 space-y-1.5">
          <div className="px-1 pb-1">
            <InternationalToolbar compact />
          </div>
          <button
            type="button"
            onClick={() => setPaletteOpen(true)}
            className="flex w-full items-center gap-2 rounded-lg px-3 py-2 text-sm font-medium text-slate-600 hover:bg-slate-100"
          >
            <Search className="h-4 w-4" />
            <span>Quick Search (Ctrl K)</span>
          </button>
          <Link
            to="/events"
            className="block rounded-lg px-3 py-2 text-sm font-medium text-slate-600 hover:bg-slate-100"
          >
            Browse Public Events
          </Link>
          <button
            type="button"
            onClick={handleLogout}
            className="flex w-full items-center gap-2 rounded-lg px-3 py-2 text-sm font-medium text-rose-600 hover:bg-rose-50"
          >
            <LogOut className="h-4 w-4" />
            <span>Sign Out</span>
          </button>
        </div>
      </aside>

      <div className="flex min-w-0 flex-1 flex-col">
        <header className="flex items-center justify-between border-b border-slate-200 bg-white px-4 py-3 lg:hidden">
          <button
            type="button"
            onClick={() => setSidebarOpen(true)}
            className="rounded-lg p-2 text-slate-600 hover:bg-slate-100"
          >
            <Menu className="h-5 w-5" />
          </button>
          <span className="text-sm font-semibold text-slate-900">{portalTitle}</span>
          <span className="w-9" />
        </header>

        <main className="mx-auto w-full max-w-6xl flex-1 p-4 sm:p-6 lg:p-8">
          <Outlet />
        </main>
      </div>
      <CommandPalette open={paletteOpen} onClose={() => setPaletteOpen(false)} />
    </div>
  );
}

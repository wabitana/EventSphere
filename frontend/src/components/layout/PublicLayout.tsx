import { useEffect, useState } from 'react';
import { Link, NavLink, Outlet, useNavigate } from 'react-router-dom';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { CalendarDays, LogOut, Menu, MessageCircle, Search, Ticket, User as UserIcon, X } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import { apiClient } from '../../lib/apiClient';
import { subscribeStompTopic } from '../../lib/stompClient';
import type { ApiResponse, ChatUnreadCount } from '../../types/api';
import { useOptionalPreferences } from '../../context/PreferencesContext';
import { messagesHomeForRole, portalHomeForRole } from '../auth/RouteGuards';
import { CommandPalette } from '../search/CommandPalette';
import { InternationalToolbar } from '../ui/InternationalToolbar';

export function PublicLayout() {
  const { user, isAuthenticated, logout } = useAuth();
  const prefs = useOptionalPreferences();
  const t = prefs?.t ?? ((_k: string, fb?: string) => fb || '');
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [mobileOpen, setMobileOpen] = useState(false);
  const [paletteOpen, setPaletteOpen] = useState(false);

  const unreadQuery = useQuery({
    queryKey: ['chat', 'unread-count', user?.id],
    enabled: Boolean(isAuthenticated && user?.id),
    refetchInterval: 20000,
    queryFn: async () => (await apiClient.get<ApiResponse<ChatUnreadCount>>('/chat/unread-count')).data.data,
  });

  useEffect(() => {
    if (!isAuthenticated || !user?.id) return;
    return subscribeStompTopic(`/topic/chat/user/${user.id}`, () => {
      void queryClient.invalidateQueries({ queryKey: ['chat', 'unread-count'] });
    });
  }, [isAuthenticated, user?.id, queryClient]);

  const unreadCount = unreadQuery.data?.unreadMessages ?? 0;

  const navLinks = [
    { to: '/events', label: 'Discover Events' },
    { to: '/categories', label: 'Categories' },
    { to: '/about', label: 'About' },
    { to: '/contact', label: 'Contact' },
  ];

  const handleLogout = async () => {
    await logout();
    navigate('/login', { replace: true, state: null });
  };

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <header className="sticky top-0 z-30 border-b border-slate-200 bg-white/90 backdrop-blur">
        <div className="mx-auto flex max-w-7xl items-center justify-between px-4 py-3.5 sm:px-6 lg:px-8">
          <Link to="/" className="flex items-center gap-2 text-lg font-bold tracking-tight text-slate-900">
            <span className="flex h-9 w-9 items-center justify-center rounded-lg bg-indigo-600 text-white">
              <Ticket className="h-5 w-5" />
            </span>
            <span>EventSphere</span>
          </Link>

          <nav className="hidden items-center gap-6 md:flex">
            {navLinks.map((item) => (
              <NavLink
                key={item.to}
                to={item.to}
                className={({ isActive }) =>
                  `text-sm font-medium transition ${
                    isActive ? 'text-indigo-600' : 'text-slate-600 hover:text-slate-900'
                  }`
                }
              >
                {item.label}
              </NavLink>
            ))}
          </nav>

          <div className="hidden items-center gap-2.5 md:flex">
            <InternationalToolbar compact />
            <button
              type="button"
              onClick={() => setPaletteOpen(true)}
              className="inline-flex items-center gap-2 rounded-lg border border-slate-200 bg-slate-50 px-3 py-1.5 text-xs font-medium text-slate-600 hover:bg-slate-100"
            >
              <Search className="h-3.5 w-3.5" />
              <span>{t('common.quickSearch', 'Quick Search')}</span>
              <kbd className="rounded bg-white px-1.5 py-0.5 text-[10px] font-bold text-slate-400 ring-1 ring-slate-200">Ctrl K</kbd>
            </button>
            {isAuthenticated && user ? (
              <>
                <Link
                  to={messagesHomeForRole(user.role)}
                  className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 bg-white px-3 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
                >
                  <MessageCircle className="h-4 w-4 text-indigo-600" />
                  <span>Chat</span>
                  {unreadCount > 0 && (
                    <span className="inline-flex min-w-5 items-center justify-center rounded-full bg-indigo-600 px-1.5 py-0.5 text-[10px] font-bold text-white">
                      {unreadCount}
                    </span>
                  )}
                </Link>
                <Link
                  to={portalHomeForRole(user.role)}
                  className="inline-flex items-center gap-1.5 rounded-lg bg-indigo-50 px-3 py-2 text-sm font-semibold text-indigo-700 hover:bg-indigo-100"
                >
                  <UserIcon className="h-4 w-4" />
                  <span>Portal ({user.role.replace('_', ' ')})</span>
                </Link>
                <button
                  type="button"
                  onClick={handleLogout}
                  className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-3 py-2 text-sm font-medium text-slate-700 hover:bg-slate-100"
                >
                  <LogOut className="h-4 w-4" />
                  <span>Sign Out</span>
                </button>
              </>
            ) : (
              <>
                <Link
                  to="/login"
                  className="rounded-lg px-3.5 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-100"
                >
                  Sign In
                </Link>
                <Link
                  to="/register"
                  className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white shadow-xs hover:bg-indigo-700"
                >
                  Get Started
                </Link>
              </>
            )}
          </div>

          <button
            type="button"
            aria-label="Toggle menu"
            onClick={() => setMobileOpen((v) => !v)}
            className="rounded-lg p-2 text-slate-600 hover:bg-slate-100 md:hidden"
          >
            {mobileOpen ? <X className="h-6 w-6" /> : <Menu className="h-6 w-6" />}
          </button>
        </div>

        {mobileOpen && (
          <div className="border-t border-slate-200 bg-white px-4 py-4 md:hidden">
            <div className="flex flex-col gap-3">
              {navLinks.map((item) => (
                <Link
                  key={item.to}
                  to={item.to}
                  onClick={() => setMobileOpen(false)}
                  className="rounded-lg px-3 py-2 text-sm font-medium text-slate-700 hover:bg-slate-100"
                >
                  {item.label}
                </Link>
              ))}
              <div className="mt-2 border-t border-slate-100 pt-3">
                <div className="mb-3">
                  <InternationalToolbar />
                </div>
                {isAuthenticated && user ? (
                  <div className="flex flex-col gap-2">
                    <Link
                      to={messagesHomeForRole(user.role)}
                      onClick={() => setMobileOpen(false)}
                      className="inline-flex items-center justify-center gap-2 rounded-lg border border-indigo-200 bg-indigo-50 px-4 py-2 text-sm font-semibold text-indigo-700"
                    >
                      <MessageCircle className="h-4 w-4" />
                      <span>Messages {unreadCount > 0 ? `(${unreadCount})` : ''}</span>
                    </Link>
                    <Link
                      to={portalHomeForRole(user.role)}
                      onClick={() => setMobileOpen(false)}
                      className="rounded-lg bg-indigo-600 px-4 py-2 text-center text-sm font-semibold text-white"
                    >
                      Open Portal
                    </Link>
                    <button
                      type="button"
                      onClick={() => {
                        setMobileOpen(false);
                        void handleLogout();
                      }}
                      className="rounded-lg border border-slate-300 px-4 py-2 text-sm font-medium text-slate-700"
                    >
                      Sign Out
                    </button>
                  </div>
                ) : (
                  <div className="flex gap-2">
                    <Link
                      to="/login"
                      onClick={() => setMobileOpen(false)}
                      className="flex-1 rounded-lg border border-slate-300 px-4 py-2 text-center text-sm font-semibold text-slate-700"
                    >
                      Sign In
                    </Link>
                    <Link
                      to="/register"
                      onClick={() => setMobileOpen(false)}
                      className="flex-1 rounded-lg bg-indigo-600 px-4 py-2 text-center text-sm font-semibold text-white"
                    >
                      Register
                    </Link>
                  </div>
                )}
              </div>
            </div>
          </div>
        )}
      </header>

      <main className="flex-1">
        <Outlet />
      </main>

      <footer className="border-t border-slate-200 bg-white">
        <div className="mx-auto flex max-w-7xl flex-col items-center justify-between gap-4 px-4 py-8 text-sm text-slate-500 sm:flex-row sm:px-6 lg:px-8">
          <div className="flex items-center gap-2 font-semibold text-slate-800">
            <CalendarDays className="h-4 w-4 text-indigo-600" />
            <span>EventSphere Platform</span>
          </div>
          <div className="flex flex-wrap items-center gap-4">
            <InternationalToolbar compact />
            <div className="flex gap-6">
              <Link to="/events" className="hover:text-slate-900">Events</Link>
              <Link to="/categories" className="hover:text-slate-900">Categories</Link>
              <Link to="/about" className="hover:text-slate-900">About</Link>
              <Link to="/contact" className="hover:text-slate-900">Contact</Link>
            </div>
          </div>
          <p>&copy; {new Date().getFullYear()} EventSphere. All rights reserved.</p>
        </div>
      </footer>
      <CommandPalette open={paletteOpen} onClose={() => setPaletteOpen(false)} />
    </div>
  );
}

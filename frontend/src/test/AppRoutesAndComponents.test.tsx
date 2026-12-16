import { describe, expect, it, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { EventCard } from '../components/events/EventCard';
import { QuickChatDrawer } from '../components/chat/QuickChatDrawer';
import { LoginPage } from '../pages/auth/LoginPage';
import { PortalLayout } from '../components/layout/PortalLayout';
import { RequireAuth, resolvePostLoginDestination } from '../components/auth/RouteGuards';
import { AuthProvider } from '../context/AuthContext';
import { PreferencesProvider } from '../context/PreferencesContext';
import { InternationalToolbar } from '../components/ui/InternationalToolbar';
import { apiClient, tokenStorage } from '../lib/apiClient';
import type { EventSummary } from '../types/api';

const sampleEvent: EventSummary = {
  id: '11111111-1111-1111-1111-111111111111',
  title: 'Addis Ababa Tech Summit',
  slug: 'addis-ababa-tech-summit',
  coverImageUrl: null,
  startAt: '2026-12-20T09:00:00Z',
  endAt: '2026-12-20T17:00:00Z',
  registrationDeadline: '2026-12-19T23:59:00Z',
  timezone: 'Africa/Addis_Ababa',
  status: 'PUBLISHED',
  featured: true,
  adminApproved: true,
  totalCapacity: 500,
  currency: 'ETB',
  minTicketPrice: 450,
  maxTicketPrice: 1500,
  category: { id: 'c1', name: 'Technology', slug: 'technology', description: null, iconName: null, active: true },
  venue: {
    id: 'v1',
    name: 'Millennium Hall',
    addressLine: 'Bole Rd',
    city: 'Addis Ababa',
    country: 'Ethiopia',
    postalCode: null,
    latitude: null,
    longitude: null,
    capacity: 500,
    timezone: 'Africa/Addis_Ababa',
    createdBy: null,
  },
  organizerId: 'o1',
  organizerName: 'Ethio Tech',
};

describe('EventSphere Frontend Components', () => {
  beforeEach(() => {
    tokenStorage.clear();
    vi.restoreAllMocks();
  });

  it('renders EventCard with venue, organizer, featured badge, and formatted price', () => {
    render(
      <MemoryRouter>
        <EventCard event={sampleEvent} />
      </MemoryRouter>
    );

    expect(screen.getByText('Addis Ababa Tech Summit')).toBeInTheDocument();
    expect(screen.getByText(/Millennium Hall, Addis Ababa/)).toBeInTheDocument();
    expect(screen.getByText(/By Ethio Tech/)).toBeInTheDocument();
    expect(screen.getByText('Featured')).toBeInTheDocument();
    expect(screen.getByText(/450\.00/)).toBeInTheDocument();
  });

  it('renders Free badge when minTicketPrice is zero', () => {
    render(
      <MemoryRouter>
        <EventCard event={{ ...sampleEvent, minTicketPrice: 0, featured: false }} />
      </MemoryRouter>
    );

    expect(screen.getByText('Free')).toBeInTheDocument();
  });

  it('renders Like, Comment, Share, and Save engagement bar on EventCard and opens Share modal', async () => {
    const user = userEvent.setup();
    render(
      <MemoryRouter>
        <EventCard
          event={sampleEvent}
          engagement={{
            eventId: sampleEvent.id,
            likesCount: 12,
            likedByMe: true,
            commentsCount: 4,
            sharesCount: 3,
            savesCount: 7,
            savedByMe: false,
          }}
        />
      </MemoryRouter>
    );

    expect(screen.getByRole('button', { name: /like addis ababa tech summit/i })).toHaveTextContent('12');
    expect(screen.getByRole('link', { name: /comment on addis ababa tech summit/i })).toHaveTextContent('4');
    expect(screen.getByRole('button', { name: /share addis ababa tech summit/i })).toHaveTextContent('3');
    expect(screen.getByRole('button', { name: /save addis ababa tech summit/i })).toHaveTextContent('7');

    await user.click(screen.getByRole('button', { name: /share addis ababa tech summit/i }));
    expect(screen.getByText(/Share Event/i)).toBeInTheDocument();
  });

  it('validates LoginPage inputs and calls /auth/login on valid submission', async () => {
    const user = userEvent.setup();
    const postSpy = vi.spyOn(apiClient, 'post').mockResolvedValueOnce({
      data: {
        success: true,
        message: 'ok',
        timestamp: new Date().toISOString(),
        data: {
          accessToken: 'jwt-access',
          refreshToken: 'jwt-refresh',
          tokenType: 'Bearer',
          expiresInSeconds: 900,
          user: {
            id: 'u1',
            email: 'attendee@eventsphere.test',
            fullName: 'Test Attendee',
            phone: null,
            role: 'ATTENDEE',
            status: 'ACTIVE',
            emailVerified: true,
            organizerApprovalStatus: null,
            createdAt: new Date().toISOString(),
          },
        },
      },
    });

    const qc = new QueryClient();
    render(
      <QueryClientProvider client={qc}>
        <AuthProvider>
          <MemoryRouter>
            <LoginPage />
          </MemoryRouter>
        </AuthProvider>
      </QueryClientProvider>
    );

    await user.click(screen.getByRole('button', { name: /sign in/i }));
    expect(await screen.findByText(/Enter a valid email address/i)).toBeInTheDocument();

    await user.type(screen.getByLabelText(/email address/i), 'attendee@eventsphere.test');
    const passwordInput = screen.getByLabelText(/^password$/i) as HTMLInputElement;
    expect(passwordInput.type).toBe('password');
    await user.click(screen.getByRole('button', { name: /show password/i }));
    expect(passwordInput.type).toBe('text');
    await user.type(passwordInput, 'StrongPass123!');
    await user.click(screen.getByRole('button', { name: /sign in/i }));

    await waitFor(() => {
      expect(postSpy).toHaveBeenCalledWith('/auth/login', {
        email: 'attendee@eventsphere.test',
        password: 'StrongPass123!',
      });
    });
  });

  it('opens QuickChatDrawer, loads messages, and sends a chat message to organizer', async () => {
    const user = userEvent.setup();
    tokenStorage.setTokens('access-tok', 'refresh-tok');

    vi.spyOn(apiClient, 'get').mockImplementation(async (url: string) => {
      if (url === '/users/me') {
        return {
          data: {
            success: true,
            message: 'ok',
            timestamp: new Date().toISOString(),
            data: {
              id: 'u-att',
              email: 'selam@eventsphere.test',
              fullName: 'Selam',
              phone: null,
              role: 'ATTENDEE',
              status: 'ACTIVE',
              emailVerified: true,
              organizerApprovalStatus: null,
              createdAt: new Date().toISOString(),
            },
          },
        };
      }
      if (url.startsWith('/chat/conversations/conv-1/messages')) {
        return {
          data: {
            success: true,
            message: 'ok',
            timestamp: new Date().toISOString(),
            data: {
              content: [
                {
                  id: 'm1',
                  conversationId: 'conv-1',
                  senderId: 'org-1',
                  senderName: 'Ethio Tech',
                  senderRole: 'ORGANIZER',
                  sentByMe: false,
                  content: 'Welcome! How can I help?',
                  read: true,
                  readAt: new Date().toISOString(),
                  createdAt: new Date().toISOString(),
                },
              ],
              page: 0,
              size: 100,
              totalElements: 1,
              totalPages: 1,
              last: true,
            },
          },
        };
      }
      return { data: { success: true, message: 'ok', timestamp: new Date().toISOString(), data: null } };
    });

    const postSpy = vi.spyOn(apiClient, 'post').mockResolvedValue({
      data: {
        success: true,
        message: 'ok',
        timestamp: new Date().toISOString(),
        data: {
          id: 'conv-1',
          organizerId: 'org-1',
          organizerName: 'Ethio Tech',
          participantId: 'u-att',
          participantName: 'Selam',
          participantRole: 'ATTENDEE',
          otherPartyId: 'org-1',
          otherPartyName: 'Ethio Tech',
          otherPartyRole: 'ORGANIZER',
          eventId: sampleEvent.id,
          eventTitle: sampleEvent.title,
          subject: sampleEvent.title,
          lastMessagePreview: null,
          lastMessageAt: new Date().toISOString(),
          unreadCount: 0,
        },
      },
    });

    const qc = new QueryClient();
    render(
      <QueryClientProvider client={qc}>
        <AuthProvider>
          <MemoryRouter>
            <QuickChatDrawer
              target={{
                organizerId: 'org-1',
                recipientName: 'Ethio Tech',
                recipientRoleLabel: 'Organizer',
                eventId: sampleEvent.id,
                subject: sampleEvent.title,
              }}
              onClose={() => {}}
            />
          </MemoryRouter>
        </AuthProvider>
      </QueryClientProvider>
    );

    expect(await screen.findByText('Welcome! How can I help?')).toBeInTheDocument();
    await user.type(screen.getByPlaceholderText(/Write a message/i), 'Is VIP seating included?');
    await user.click(screen.getByRole('button', { name: /send/i }));

    await waitFor(() => {
      expect(postSpy).toHaveBeenCalledWith('/chat/conversations/conv-1/messages', {
        content: 'Is VIP seating included?',
      });
    });
  });

  it('redirects SUPER_ADMIN and ORGANIZER to their own portals even when state.from points to /attendee', async () => {
    expect(resolvePostLoginDestination('SUPER_ADMIN', '/attendee')).toBe('/admin');
    expect(resolvePostLoginDestination('ORGANIZER', '/attendee/bookings')).toBe('/organizer');
    expect(resolvePostLoginDestination('ATTENDEE', '/admin/users')).toBe('/attendee');
    expect(resolvePostLoginDestination('ORGANIZER', '/events/123')).toBe('/events/123');

    const user = userEvent.setup();
    vi.spyOn(apiClient, 'post').mockResolvedValueOnce({
      data: {
        success: true,
        message: 'ok',
        timestamp: new Date().toISOString(),
        data: {
          accessToken: 'jwt-admin',
          refreshToken: 'jwt-refresh',
          tokenType: 'Bearer',
          expiresInSeconds: 900,
          user: {
            id: 'admin-1',
            email: 'admin@eventsphere.com',
            fullName: 'EventSphere Super Admin',
            phone: null,
            role: 'SUPER_ADMIN',
            status: 'ACTIVE',
            emailVerified: true,
            organizerApprovalStatus: null,
            createdAt: new Date().toISOString(),
          },
        },
      },
    });

    const qc = new QueryClient();
    render(
      <QueryClientProvider client={qc}>
        <AuthProvider>
          <MemoryRouter initialEntries={[{ pathname: '/login', state: { from: '/attendee' } }]}>
            <Routes>
              <Route path="/login" element={<LoginPage />} />
              <Route path="/admin" element={<div>Super Admin Home</div>} />
              <Route path="/attendee" element={<div>Attendee Home</div>} />
            </Routes>
          </MemoryRouter>
        </AuthProvider>
      </QueryClientProvider>
    );

    await user.type(screen.getByLabelText(/email address/i), 'admin@eventsphere.com');
    await user.type(screen.getByLabelText(/^password$/i), 'AdminPass123!');
    await user.click(screen.getByRole('button', { name: /sign in/i }));

    expect(await screen.findByText('Super Admin Home')).toBeInTheDocument();
  });

  it('clears tokens and lands cleanly on /login without capturing stale portal state on Sign Out', async () => {
    const user = userEvent.setup();
    tokenStorage.setTokens('access-1', 'refresh-1');

    vi.spyOn(apiClient, 'get').mockImplementation(async (url: string) => {
      if (url === '/users/me') {
        return {
          data: {
            success: true,
            message: 'ok',
            timestamp: new Date().toISOString(),
            data: {
              id: 'u1',
              email: 'wabitena10@gmail.com',
              fullName: 'Wabi Attendee',
              phone: null,
              role: 'ATTENDEE',
              status: 'ACTIVE',
              emailVerified: true,
              organizerApprovalStatus: null,
              createdAt: new Date().toISOString(),
            },
          },
        };
      }
      return { data: { success: true, message: 'ok', timestamp: new Date().toISOString(), data: { unreadMessages: 0, unreadConversations: 0 } } };
    });

    const qc = new QueryClient();
    render(
      <QueryClientProvider client={qc}>
        <AuthProvider>
          <MemoryRouter initialEntries={['/attendee']}>
            <Routes>
              <Route path="/login" element={<LoginPage />} />
              <Route element={<RequireAuth />}>
                <Route element={<PortalLayout portalTitle="Attendee Portal" navItems={[]} />}>
                  <Route path="/attendee" element={<div>Attendee Body</div>} />
                </Route>
              </Route>
            </Routes>
          </MemoryRouter>
        </AuthProvider>
      </QueryClientProvider>
    );

    expect(await screen.findByText('Attendee Body')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /sign out/i }));

    expect(await screen.findByText('Sign in to your account')).toBeInTheDocument();
    expect(tokenStorage.getAccessToken()).toBeNull();
    expect(tokenStorage.getRefreshToken()).toBeNull();
  });

  it('switches language to Arabic (RTL), switches display currency to USD, and toggles dark mode', async () => {
    const user = userEvent.setup();
    render(
      <PreferencesProvider>
        <MemoryRouter>
          <InternationalToolbar />
          <EventCard
            event={sampleEvent}
            meta={{
              eventId: sampleEvent.id,
              eventFormat: 'HYBRID',
              eventLanguage: 'am',
              viewsCount: 42,
            }}
          />
        </MemoryRouter>
      </PreferencesProvider>
    );

    expect(screen.getByText('HYBRID')).toBeInTheDocument();
    expect(screen.getByText('42')).toBeInTheDocument();

    await user.selectOptions(screen.getByLabelText(/interface language/i), 'ar');
    expect(document.documentElement.dir).toBe('rtl');
    expect(document.documentElement.lang).toBe('ar');

    await user.selectOptions(screen.getByLabelText(/display currency/i), 'USD');
    expect(await screen.findByText(/\$3\.60/)).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /switch to dark mode/i }));
    expect(document.documentElement.classList.contains('dark')).toBe(true);

    // Reset globals so test isolation holds
    await user.selectOptions(screen.getByLabelText(/interface language/i), 'en');
    await user.click(screen.getByRole('button', { name: /switch to light mode/i }));
  });
});

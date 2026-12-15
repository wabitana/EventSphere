import { describe, expect, it, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { EventCard } from '../components/events/EventCard';
import { LoginPage } from '../pages/auth/LoginPage';
import { AuthProvider } from '../context/AuthContext';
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
    await user.type(screen.getByLabelText(/password/i), 'StrongPass123!');
    await user.click(screen.getByRole('button', { name: /sign in/i }));

    await waitFor(() => {
      expect(postSpy).toHaveBeenCalledWith('/auth/login', {
        email: 'attendee@eventsphere.test',
        password: 'StrongPass123!',
      });
    });
  });
});

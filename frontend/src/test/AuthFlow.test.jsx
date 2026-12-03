import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AppRoutes } from '../App';
import { AuthProvider } from '../context/AuthContext';
import * as authApi from '../api/authApi';

vi.mock('../api/authApi', () => ({
  registerUser: vi.fn(),
  loginUser: vi.fn(),
  fetchCurrentUser: vi.fn(),
}));

vi.mock('../api/adminFlightApi', () => ({
  getAdminFlights: vi.fn().mockResolvedValue({
    content: [],
    page: 0,
    size: 8,
    totalElements: 0,
    totalPages: 0,
    first: true,
    last: true,
  }),
  createAdminFlight: vi.fn(),
  updateAdminFlight: vi.fn(),
  deleteAdminFlight: vi.fn(),
  getAdminAnalytics: vi.fn().mockResolvedValue({
    totalFlights: 0,
    scheduledFlights: 0,
    cancelledFlights: 0,
    totalBookings: 0,
    confirmedBookings: 0,
    cancelledBookings: 0,
    totalConfirmedRevenue: 0,
    totalSeatCapacity: 0,
    bookedSeats: 0,
    occupancyRatePercent: 0,
    topRoutes: [],
  }),
}));

function renderApp(initialEntries = ['/']) {
  return render(
    <MemoryRouter initialEntries={initialEntries}>
      <AuthProvider>
        <AppRoutes />
      </AuthProvider>
    </MemoryRouter>
  );
}

describe('FlySmart Phase 5 Authentication & Routing Flows', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    window.localStorage.clear();
  });

  it('registers a new traveler, stores JWT, and navigates to the Account page', async () => {
    const user = userEvent.setup();
    authApi.registerUser.mockResolvedValue({
      accessToken: 'jwt-register-token',
      tokenType: 'Bearer',
      expiresInMs: 86400000,
      user: {
        id: 1,
        fullName: 'Aarav Sharma',
        email: 'aarav@flysmart.com',
        phone: '+91 9876543210',
        role: 'USER',
      },
    });

    renderApp(['/register']);

    await user.type(screen.getByLabelText(/full name/i), 'Aarav Sharma');
    await user.type(screen.getByLabelText(/email address/i), 'aarav@flysmart.com');
    await user.type(screen.getByLabelText(/phone number/i), '+91 9876543210');
    await user.type(screen.getByLabelText(/^password$/i), 'StrongPass123');
    await user.type(screen.getByLabelText(/confirm password/i), 'StrongPass123');

    await user.click(screen.getByRole('button', { name: /create account/i }));

    await waitFor(() => {
      expect(authApi.registerUser).toHaveBeenCalledWith({
        fullName: 'Aarav Sharma',
        email: 'aarav@flysmart.com',
        phone: '+91 9876543210',
        password: 'StrongPass123',
      });
    });

    expect(window.localStorage.getItem('flysmart_access_token')).toBe('jwt-register-token');
    expect(await screen.findByText(/authenticated flysmart profile/i)).toBeInTheDocument();
    expect(screen.getByText('aarav@flysmart.com')).toBeInTheDocument();
  });

  it('validates mismatched passwords and displays backend duplicate email errors on registration', async () => {
    const user = userEvent.setup();
    authApi.registerUser.mockRejectedValue({
      response: {
        status: 409,
        data: {
          message: 'An account with this email is already registered.',
        },
      },
    });

    renderApp(['/register']);

    await user.type(screen.getByLabelText(/full name/i), 'Aarav Sharma');
    await user.type(screen.getByLabelText(/email address/i), 'dup@flysmart.com');
    await user.type(screen.getByLabelText(/^password$/i), 'StrongPass123');
    await user.type(screen.getByLabelText(/confirm password/i), 'DifferentPass');
    await user.click(screen.getByRole('button', { name: /create account/i }));

    expect(screen.getByText(/passwords do not match/i)).toBeInTheDocument();
    expect(authApi.registerUser).not.toHaveBeenCalled();

    await user.clear(screen.getByLabelText(/confirm password/i));
    await user.type(screen.getByLabelText(/confirm password/i), 'StrongPass123');
    await user.click(screen.getByRole('button', { name: /create account/i }));

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'An account with this email is already registered.'
    );
  });

  it('logs in a user, shows Account page, and clears JWT on sign out', async () => {
    const user = userEvent.setup();
    authApi.loginUser.mockResolvedValue({
      accessToken: 'jwt-login-token',
      tokenType: 'Bearer',
      expiresInMs: 86400000,
      user: {
        id: 2,
        fullName: 'Riya Kapoor',
        email: 'riya@flysmart.com',
        phone: null,
        role: 'USER',
      },
    });

    renderApp(['/login']);

    await user.type(screen.getByLabelText(/email address/i), 'riya@flysmart.com');
    await user.type(screen.getByLabelText(/^password$/i), 'ValidPass123');
    await user.click(screen.getByRole('button', { name: /sign in/i }));

    expect(await screen.findByText(/authenticated flysmart profile/i)).toBeInTheDocument();
    expect(window.localStorage.getItem('flysmart_access_token')).toBe('jwt-login-token');

    await user.click(screen.getAllByRole('button', { name: /sign out/i })[0]);

    expect(window.localStorage.getItem('flysmart_access_token')).toBeNull();
    expect(await screen.findByRole('heading', { name: /sign in/i })).toBeInTheDocument();
  });

  it('displays backend error message when login credentials are invalid', async () => {
    const user = userEvent.setup();
    authApi.loginUser.mockRejectedValue({
      response: {
        status: 401,
        data: {
          message: 'Invalid email or password.',
        },
      },
    });

    renderApp(['/login']);

    await user.type(screen.getByLabelText(/email address/i), 'riya@flysmart.com');
    await user.type(screen.getByLabelText(/^password$/i), 'WrongPassword');
    await user.click(screen.getByRole('button', { name: /sign in/i }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Invalid email or password.');
    expect(window.localStorage.getItem('flysmart_access_token')).toBeNull();
  });

  it('protects /account and /admin routes based on authentication and role', async () => {
    renderApp(['/account']);
    expect(await screen.findByRole('heading', { name: /sign in/i })).toBeInTheDocument();

    window.localStorage.setItem('flysmart_access_token', 'valid-user-jwt');
    authApi.fetchCurrentUser.mockResolvedValue({
      id: 3,
      fullName: 'Standard Traveler',
      email: 'user@flysmart.com',
      phone: null,
      role: 'USER',
    });

    renderApp(['/admin']);
    expect(await screen.findByText(/authenticated flysmart profile/i)).toBeInTheDocument();

    window.localStorage.setItem('flysmart_access_token', 'valid-admin-jwt');
    authApi.fetchCurrentUser.mockResolvedValue({
      id: 4,
      fullName: 'FlySmart Admin',
      email: 'admin@flysmart.com',
      phone: null,
      role: 'ADMIN',
    });

    renderApp(['/admin']);
    expect(await screen.findByText(/flysmart admin portal/i)).toBeInTheDocument();
  });
});

import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AppRoutes } from '../App';
import { AuthProvider } from '../context/AuthContext';
import * as authApi from '../api/authApi';
import * as flightApi from '../api/flightApi';
import * as bookingApi from '../api/bookingApi';
import * as adminFlightApi from '../api/adminFlightApi';

vi.mock('../api/authApi', () => ({
  registerUser: vi.fn(),
  loginUser: vi.fn(),
  fetchCurrentUser: vi.fn(),
}));

vi.mock('../api/flightApi', () => ({
  searchFlights: vi.fn(),
  getFlightById: vi.fn(),
}));

vi.mock('../api/bookingApi', () => ({
  createBooking: vi.fn(),
  getMyBookings: vi.fn(),
  getBookingByPnr: vi.fn(),
  cancelBooking: vi.fn(),
}));

vi.mock('../api/adminFlightApi', () => ({
  getAdminFlights: vi.fn(),
  createAdminFlight: vi.fn(),
  updateAdminFlight: vi.fn(),
  deleteAdminFlight: vi.fn(),
}));

const SAMPLE_FLIGHT = {
  id: 10,
  flightNumber: 'FS101',
  airlineName: 'FlySmart Airways',
  sourceCode: 'DEL',
  sourceCity: 'New Delhi',
  destinationCode: 'BOM',
  destinationCity: 'Mumbai',
  departureTime: '2027-08-15T09:30:00',
  arrivalTime: '2027-08-15T11:45:00',
  durationMinutes: 135,
  totalSeats: 180,
  availableSeats: 42,
  price: 4500,
  status: 'SCHEDULED',
};

const SAMPLE_BOOKING = {
  id: 55,
  pnr: 'FS8K4M2P',
  status: 'CONFIRMED',
  passengerCount: 2,
  pricePerSeat: 4500,
  totalAmount: 9000,
  bookedAt: '2027-08-01T10:00:00',
  cancelledAt: null,
  flight: SAMPLE_FLIGHT,
  passengers: [
    { id: 1, fullName: 'Aarav Sharma', age: 29, gender: 'MALE', seatNumber: '1A' },
    { id: 2, fullName: 'Meera Sharma', age: 27, gender: 'FEMALE', seatNumber: '1B' },
  ],
};

function renderWithRouter(initialEntries) {
  return render(
    <MemoryRouter initialEntries={initialEntries}>
      <AuthProvider>
        <AppRoutes />
      </AuthProvider>
    </MemoryRouter>
  );
}

describe('FlySmart Phase 6 Search, Booking, PNR & Admin Flows', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    window.localStorage.clear();
  });

  it('searches flights from the Home page and renders paginated results', async () => {
    const user = userEvent.setup();
    flightApi.searchFlights.mockResolvedValue({
      content: [SAMPLE_FLIGHT],
      page: 0,
      size: 6,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true,
    });

    renderWithRouter(['/']);

    await user.click(screen.getByRole('button', { name: /search flights/i }));

    await waitFor(() => {
      expect(flightApi.searchFlights).toHaveBeenCalledWith(
        expect.objectContaining({
          source: 'DEL',
          destination: 'BOM',
          passengers: 1,
        })
      );
    });

    expect(await screen.findByText('FS101')).toBeInTheDocument();
    expect(screen.getByText(/42 of 180 seats left/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /book ticket/i })).toBeEnabled();
  });

  it('books tickets for multiple passengers and displays the confirmed PNR ticket', async () => {
    const user = userEvent.setup();
    window.localStorage.setItem('flysmart_access_token', 'user-jwt');
    authApi.fetchCurrentUser.mockResolvedValue({
      id: 1,
      fullName: 'Aarav Sharma',
      email: 'aarav@flysmart.com',
      role: 'USER',
    });
    flightApi.getFlightById.mockResolvedValue(SAMPLE_FLIGHT);
    bookingApi.createBooking.mockResolvedValue(SAMPLE_BOOKING);

    renderWithRouter(['/book/10?passengers=2']);

    expect(await screen.findByText(/traveler details/i)).toBeInTheDocument();

    await user.type(screen.getByLabelText(/age/i, { selector: '#p-age-0' }), '29');
    await user.type(screen.getByLabelText(/full name/i, { selector: '#p-name-1' }), 'Meera Sharma');
    await user.type(screen.getByLabelText(/age/i, { selector: '#p-age-1' }), '27');
    await user.selectOptions(screen.getByLabelText(/gender/i, { selector: '#p-gender-1' }), 'FEMALE');

    await user.click(screen.getByRole('button', { name: /confirm booking/i }));

    await waitFor(() => {
      expect(bookingApi.createBooking).toHaveBeenCalledWith({
        flightId: 10,
        passengers: [
          { fullName: 'Aarav Sharma', age: 29, gender: 'MALE' },
          { fullName: 'Meera Sharma', age: 27, gender: 'FEMALE' },
        ],
      });
    });

    expect(await screen.findByText(/reservation confirmed/i)).toBeInTheDocument();
    expect(screen.getAllByText('FS8K4M2P').length).toBeGreaterThanOrEqual(1);
    expect(screen.getByText(/seat 1a/i)).toBeInTheDocument();
    expect(screen.getByText(/seat 1b/i)).toBeInTheDocument();
  });

  it('loads booking history and cancels a confirmed booking', async () => {
    const user = userEvent.setup();
    window.localStorage.setItem('flysmart_access_token', 'user-jwt');
    authApi.fetchCurrentUser.mockResolvedValue({
      id: 1,
      fullName: 'Aarav Sharma',
      email: 'aarav@flysmart.com',
      role: 'USER',
    });
    bookingApi.getMyBookings.mockResolvedValue([SAMPLE_BOOKING]);
    bookingApi.cancelBooking.mockResolvedValue({
      ...SAMPLE_BOOKING,
      status: 'CANCELLED',
      cancelledAt: '2027-08-02T14:30:00',
    });

    renderWithRouter(['/bookings']);

    expect(await screen.findByText('FS8K4M2P')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /cancel booking/i }));
    await user.click(screen.getByRole('button', { name: /yes, cancel ticket/i }));

    await waitFor(() => {
      expect(bookingApi.cancelBooking).toHaveBeenCalledWith('FS8K4M2P');
    });

    expect(await screen.findByText(/has been cancelled and seats were restored/i)).toBeInTheDocument();
  });

  it('allows ADMIN to create, update, and handle safe deletion conflicts on flights', async () => {
    const user = userEvent.setup();
    window.localStorage.setItem('flysmart_access_token', 'admin-jwt');
    authApi.fetchCurrentUser.mockResolvedValue({
      id: 2,
      fullName: 'Admin User',
      email: 'admin@flysmart.com',
      role: 'ADMIN',
    });
    adminFlightApi.getAdminFlights.mockResolvedValue({
      content: [SAMPLE_FLIGHT],
      page: 0,
      size: 8,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true,
    });
    adminFlightApi.createAdminFlight.mockResolvedValue({
      ...SAMPLE_FLIGHT,
      id: 11,
      flightNumber: 'FS202',
    });
    adminFlightApi.updateAdminFlight.mockResolvedValue({
      ...SAMPLE_FLIGHT,
      price: 5200,
    });
    adminFlightApi.deleteAdminFlight.mockRejectedValue({
      response: {
        status: 409,
        data: {
          message: 'Cannot delete flight with active confirmed bookings. Cancel the flight instead.',
        },
      },
    });

    renderWithRouter(['/admin']);

    expect(await screen.findByText('FS101')).toBeInTheDocument();

    // Add Flight
    await user.click(screen.getByRole('button', { name: /^add flight$/i }));
    await user.type(screen.getByLabelText(/flight number/i), 'FS202');
    await user.type(screen.getByLabelText(/source code/i), 'BLR');
    await user.type(screen.getByLabelText(/source city/i), 'Bengaluru');
    await user.type(screen.getByLabelText(/destination code/i), 'DEL');
    await user.type(screen.getByLabelText(/destination city/i), 'New Delhi');
    await user.type(screen.getByLabelText(/departure time/i), '2027-09-01T10:00');
    await user.type(screen.getByLabelText(/arrival time/i), '2027-09-01T12:45');
    await user.type(screen.getByLabelText(/ticket price/i), '4900');
    await user.click(screen.getByRole('button', { name: /create flight/i }));

    await waitFor(() => {
      expect(adminFlightApi.createAdminFlight).toHaveBeenCalledWith(
        expect.objectContaining({
          flightNumber: 'FS202',
          sourceCode: 'BLR',
          destinationCode: 'DEL',
          price: 4900,
        })
      );
    });
    expect(await screen.findByText(/flight fs202 created successfully/i)).toBeInTheDocument();

    // Edit Flight
    await user.click(screen.getByRole('button', { name: /edit fs101/i }));
    const priceInput = screen.getByLabelText(/ticket price/i);
    await user.clear(priceInput);
    await user.type(priceInput, '5200');
    await user.click(screen.getByRole('button', { name: /save changes/i }));

    await waitFor(() => {
      expect(adminFlightApi.updateAdminFlight).toHaveBeenCalledWith(
        10,
        expect.objectContaining({ price: 5200 })
      );
    });

    // Safe Delete Conflict Display
    await user.click(screen.getByRole('button', { name: /delete fs101/i }));
    await user.click(screen.getByRole('button', { name: /^confirm$/i }));

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Cannot delete flight with active confirmed bookings. Cancel the flight instead.'
    );
  });
});

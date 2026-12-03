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
import * as flightWatchApi from '../api/flightWatchApi';

vi.mock('../api/authApi', () => ({
  registerUser: vi.fn(),
  loginUser: vi.fn(),
  fetchCurrentUser: vi.fn(),
}));

vi.mock('../api/flightApi', () => ({
  browseFlights: vi.fn(),
  getFlightSummary: vi.fn(),
  searchFlights: vi.fn(),
  getFlightById: vi.fn(),
  getFlightSeatMap: vi.fn(),
}));

vi.mock('../api/bookingApi', () => ({
  createBooking: vi.fn(),
  getMyBookings: vi.fn(),
  getBookingByPnr: vi.fn(),
  cancelBooking: vi.fn(),
  downloadBoardingPassPdf: vi.fn(),
  getBookingNotifications: vi.fn(),
  resendBookingNotifications: vi.fn(),
}));

vi.mock('../api/adminFlightApi', () => ({
  getAdminFlights: vi.fn(),
  createAdminFlight: vi.fn(),
  updateAdminFlight: vi.fn(),
  deleteAdminFlight: vi.fn(),
  getAdminAnalytics: vi.fn(),
}));

vi.mock('../api/flightWatchApi', () => ({
  createFlightWatch: vi.fn(),
  getMyFlightWatches: vi.fn(),
  removeFlightWatch: vi.fn(),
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
    flightApi.getFlightSummary.mockResolvedValue({
      totalScheduledFlights: 15,
      uniqueRoutes: 11,
      totalAvailableSeats: 2290,
      minPrice: 2850,
      maxPrice: 6490,
      averagePrice: 4620,
    });
  });

  it('browses all scheduled flights, summary stats, and filters by max fare rate', async () => {
    const user = userEvent.setup();
    flightApi.browseFlights.mockResolvedValue({
      content: [SAMPLE_FLIGHT],
      page: 0,
      size: 6,
      totalElements: 15,
      totalPages: 3,
      first: true,
      last: false,
    });

    renderWithRouter(['/flights']);

    expect(await screen.findByText(/flight schedule & fare directory/i)).toBeInTheDocument();
    expect(screen.getAllByText('15').length).toBeGreaterThanOrEqual(2);
    expect(screen.getByText(/morning departure/i)).toBeInTheDocument();

    await user.selectOptions(screen.getByLabelText(/max fare/i), '5000');

    await waitFor(() => {
      expect(flightApi.browseFlights).toHaveBeenLastCalledWith(
        expect.objectContaining({
          maxPrice: 5000,
        })
      );
    });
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
    flightApi.getFlightSeatMap.mockResolvedValue({
      flightId: 10,
      flightNumber: 'FS101',
      totalSeats: 18,
      availableSeats: 16,
      seatsPerRow: 6,
      occupiedSeats: ['1A', '1B'],
    });
    bookingApi.createBooking.mockResolvedValue(SAMPLE_BOOKING);
    bookingApi.getBookingNotifications.mockResolvedValue([
      {
        id: 1,
        channel: 'EMAIL',
        status: 'SIMULATED',
        recipient: 'aarav@flysmart.com',
        subject: 'FlySmart E-Ticket Confirmed · PNR FS8K4M2P (DEL -> BOM)',
        messagePreview: 'Hello Aarav Sharma, Your FlySmart reservation is CONFIRMED!',
        actionUrl: null,
        createdAt: '2027-08-01T10:00:02Z',
      },
      {
        id: 2,
        channel: 'WHATSAPP',
        status: 'READY_LINK',
        recipient: '+91 9876543210',
        subject: 'WhatsApp E-Ticket Alert · FS8K4M2P',
        messagePreview: 'FlySmart Ticket Confirmed! PNR: FS8K4M2P',
        actionUrl: 'https://wa.me/919876543210?text=FlySmart',
        createdAt: '2027-08-01T10:00:02Z',
      },
    ]);
    bookingApi.resendBookingNotifications.mockResolvedValue([]);

    renderWithRouter(['/book/10?passengers=2']);

    expect(await screen.findByText(/traveler details/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /seat 1a occupied/i })).toBeDisabled();

    // Clicking Confirm Booking before filling Age shows a visible validation summary
    await user.click(screen.getByRole('button', { name: /confirm booking/i }));
    expect(await screen.findByText(/passenger 1: please enter a valid age/i)).toBeInTheDocument();
    expect(bookingApi.createBooking).not.toHaveBeenCalled();

    await user.type(screen.getByLabelText(/age/i, { selector: '#p-age-0' }), '29');
    await user.type(screen.getByLabelText(/full name/i, { selector: '#p-name-1' }), 'Meera Sharma');
    await user.type(screen.getByLabelText(/age/i, { selector: '#p-age-1' }), '27');
    await user.selectOptions(screen.getByLabelText(/gender/i, { selector: '#p-gender-1' }), 'FEMALE');

    await user.click(screen.getByRole('button', { name: /seat 2a available/i }));
    await user.click(screen.getByRole('button', { name: /seat 2b available/i }));

    await user.click(screen.getByRole('button', { name: /confirm booking/i }));

    await waitFor(() => {
      expect(bookingApi.createBooking).toHaveBeenCalledWith({
        flightId: 10,
        passengers: [
          { fullName: 'Aarav Sharma', age: 29, gender: 'MALE', seatNumber: '2A' },
          { fullName: 'Meera Sharma', age: 27, gender: 'FEMALE', seatNumber: '2B' },
        ],
      });
    });

    expect(await screen.findByText(/reservation confirmed/i)).toBeInTheDocument();
    expect(screen.getAllByText('FS8K4M2P').length).toBeGreaterThanOrEqual(1);
    expect(screen.getByText(/seat 1a/i)).toBeInTheDocument();
    expect(screen.getByText(/seat 1b/i)).toBeInTheDocument();
    expect(await screen.findByText('aarav@flysmart.com')).toBeInTheDocument();
    expect(screen.getByText('+91 9876543210')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /add to calendar/i })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /open whatsapp ticket/i })).toHaveAttribute(
      'href',
      'https://wa.me/919876543210?text=FlySmart'
    );

    bookingApi.downloadBoardingPassPdf.mockResolvedValue();
    await user.click(screen.getByRole('button', { name: /download boarding pass/i }));
    await waitFor(() => {
      expect(bookingApi.downloadBoardingPassPdf).toHaveBeenCalledWith('FS8K4M2P');
    });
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
    adminFlightApi.getAdminAnalytics.mockResolvedValue({
      totalFlights: 1,
      scheduledFlights: 1,
      cancelledFlights: 0,
      totalBookings: 2,
      confirmedBookings: 2,
      cancelledBookings: 0,
      totalConfirmedRevenue: 9000,
      totalSeatCapacity: 180,
      bookedSeats: 2,
      occupancyRatePercent: 1.1,
      topRoutes: [
        { sourceCode: 'DEL', destinationCode: 'BOM', bookingCount: 2, revenue: 9000 },
      ],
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
    expect(screen.getByText(/confirmed revenue/i)).toBeInTheDocument();
    expect(screen.getByText(/1\.1%/i)).toBeInTheDocument();
    expect(screen.getByText(/top performing routes/i)).toBeInTheDocument();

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

  it('creates a fare drop alert from FlightCard and renders triggered alerts on AlertsPage', async () => {
    const user = userEvent.setup();
    window.localStorage.setItem('flysmart_access_token', 'user-jwt');
    authApi.fetchCurrentUser.mockResolvedValue({
      id: 1,
      fullName: 'Aarav Sharma',
      email: 'aarav@flysmart.com',
      role: 'USER',
    });
    flightApi.browseFlights.mockResolvedValue({
      content: [SAMPLE_FLIGHT],
      page: 0,
      size: 6,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true,
    });
    flightWatchApi.createFlightWatch.mockResolvedValue({
      id: 99,
      watchType: 'FARE_DROP',
      status: 'ACTIVE',
      baselinePrice: 4500,
      targetPrice: 4000,
      requiredSeats: 1,
      flight: SAMPLE_FLIGHT,
    });

    const firstRender = renderWithRouter(['/flights']);
    expect(await screen.findByText('FS101')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /watch fare/i }));
    await user.type(screen.getByLabelText(/notify if fare drops below/i), '4000');
    await user.click(screen.getByRole('button', { name: /save fare alert/i }));

    await waitFor(() => {
      expect(flightWatchApi.createFlightWatch).toHaveBeenCalledWith({
        flightId: 10,
        watchType: 'FARE_DROP',
        targetPrice: 4000,
        requiredSeats: 1,
      });
    });
    expect(await screen.findByText(/fare alert active below/i)).toBeInTheDocument();
    firstRender.unmount();

    flightWatchApi.getMyFlightWatches.mockResolvedValue([
      {
        id: 99,
        watchType: 'FARE_DROP',
        status: 'TRIGGERED',
        baselinePrice: 4500,
        targetPrice: 4000,
        requiredSeats: 1,
        alertMessage: 'Fare dropped on FS101 (DEL -> BOM) from INR 4500.00 to INR 3800.00!',
        actionUrl: 'https://wa.me/919876543210?text=FareDrop',
        triggeredAt: '2027-08-01T12:00:00Z',
        createdAt: '2027-08-01T10:00:00Z',
        flight: { ...SAMPLE_FLIGHT, price: 3800 },
      },
    ]);
    flightWatchApi.removeFlightWatch.mockResolvedValue();

    renderWithRouter(['/alerts']);
    expect(await screen.findByText(/fare drop alerts & waitlist/i)).toBeInTheDocument();
    expect(await screen.findByText(/alert triggered/i)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /open whatsapp alert/i })).toHaveAttribute(
      'href',
      'https://wa.me/919876543210?text=FareDrop'
    );

    await user.click(screen.getByRole('button', { name: /remove/i }));
    await waitFor(() => {
      expect(flightWatchApi.removeFlightWatch).toHaveBeenCalledWith(99);
    });
  });
});

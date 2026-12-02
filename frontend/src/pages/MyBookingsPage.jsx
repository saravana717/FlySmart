import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { AlertCircle, CheckCircle2, Search, Ticket } from 'lucide-react';
import { cancelBooking, getMyBookings } from '../api/bookingApi';
import PnrTicketCard from '../components/PnrTicketCard';
import { extractApiError } from '../utils/errorUtils';

export default function MyBookingsPage() {
  const navigate = useNavigate();

  const [bookings, setBookings] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [statusMessage, setStatusMessage] = useState('');
  const [filter, setFilter] = useState('ALL');
  const [pnrLookup, setPnrLookup] = useState('');
  const [cancellingPnr, setCancellingPnr] = useState('');

  const loadBookings = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await getMyBookings();
      setBookings(Array.isArray(data) ? data : []);
    } catch (err) {
      const parsed = extractApiError(err, 'Unable to load your booking history.');
      setError(parsed.message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadBookings();
  }, [loadBookings]);

  const filteredBookings = useMemo(() => {
    if (filter === 'ALL') return bookings;
    return bookings.filter((b) => b.status === filter);
  }, [bookings, filter]);

  const handlePnrLookup = (event) => {
    event.preventDefault();
    const trimmed = pnrLookup.trim().toUpperCase();
    if (!trimmed) return;
    navigate(`/bookings/${trimmed}`);
  };

  const handleCancel = async (pnr) => {
    setCancellingPnr(pnr);
    setError('');
    setStatusMessage('');
    try {
      const updated = await cancelBooking(pnr);
      setBookings((prev) => prev.map((b) => (b.pnr === updated.pnr ? updated : b)));
      setStatusMessage(`Booking ${updated.pnr} has been cancelled and seats were restored.`);
    } catch (err) {
      const parsed = extractApiError(err, 'Unable to cancel booking.');
      setError(parsed.message);
    } finally {
      setCancellingPnr('');
    }
  };

  return (
    <section className="page-section">
      <div className="container">
        <div className="page-header-row">
          <div>
            <h1 className="page-title">My Bookings</h1>
            <p className="page-subtitle">
              Track your confirmed itineraries, passenger seat numbers, and cancellations.
            </p>
          </div>

          <form className="pnr-lookup-form" onSubmit={handlePnrLookup}>
            <input
              type="text"
              maxLength={10}
              className="form-input uppercase-input"
              placeholder="Lookup PNR (e.g. FS8K4M2P)"
              aria-label="Lookup PNR"
              value={pnrLookup}
              onChange={(e) => setPnrLookup(e.target.value)}
            />
            <button type="submit" className="btn btn-secondary">
              <Search size={16} />
              <span>Find PNR</span>
            </button>
          </form>
        </div>

        <div className="filter-tab-row">
          {['ALL', 'CONFIRMED', 'CANCELLED'].map((tab) => (
            <button
              key={tab}
              type="button"
              className={`filter-tab ${filter === tab ? 'active' : ''}`}
              onClick={() => setFilter(tab)}
            >
              {tab === 'ALL' ? `All (${bookings.length})` : tab}
            </button>
          ))}
        </div>

        {statusMessage && (
          <div className="alert-banner alert-success" role="status">
            <CheckCircle2 size={18} style={{ flexShrink: 0, marginTop: 1 }} />
            <span>{statusMessage}</span>
          </div>
        )}

        {error && (
          <div className="alert-banner alert-error" role="alert">
            <AlertCircle size={18} style={{ flexShrink: 0, marginTop: 1 }} />
            <span>{error}</span>
          </div>
        )}

        {loading && (
          <div className="loading-screen" role="status" aria-live="polite">
            <div className="spinner" />
            <span>Loading your booking history...</span>
          </div>
        )}

        {!loading && filteredBookings.length === 0 && (
          <div className="empty-state-card">
            <Ticket size={36} color="#0284C7" />
            <h2>No bookings to display</h2>
            <p>
              {bookings.length === 0
                ? 'You have not booked any flights yet. Search available flights to reserve your first trip!'
                : 'No bookings match the selected status filter.'}
            </p>
            <Link to="/flights" className="btn btn-primary">
              Search Flights
            </Link>
          </div>
        )}

        {!loading && filteredBookings.length > 0 && (
          <div className="bookings-stack">
            {filteredBookings.map((booking) => (
              <PnrTicketCard
                key={booking.pnr}
                booking={booking}
                onCancel={handleCancel}
                cancelling={cancellingPnr === booking.pnr}
              />
            ))}
          </div>
        )}
      </div>
    </section>
  );
}

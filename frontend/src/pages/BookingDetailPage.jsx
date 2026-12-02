import { useCallback, useEffect, useState } from 'react';
import { Link, useLocation, useParams } from 'react-router-dom';
import { AlertCircle, ArrowLeft, CheckCircle2 } from 'lucide-react';
import { cancelBooking, getBookingByPnr } from '../api/bookingApi';
import PnrTicketCard from '../components/PnrTicketCard';
import { extractApiError } from '../utils/errorUtils';

export default function BookingDetailPage() {
  const { pnr } = useParams();
  const location = useLocation();
  const initialBooking = location.state?.booking || null;
  const justBooked = Boolean(location.state?.justBooked);

  const [booking, setBooking] = useState(initialBooking);
  const [loading, setLoading] = useState(!initialBooking);
  const [error, setError] = useState('');
  const [actionMessage, setActionMessage] = useState('');
  const [cancelling, setCancelling] = useState(false);

  const loadBooking = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await getBookingByPnr(pnr);
      setBooking(data);
    } catch (err) {
      const parsed = extractApiError(err, 'Unable to load booking ticket.');
      setError(parsed.message);
    } finally {
      setLoading(false);
    }
  }, [pnr]);

  useEffect(() => {
    if (!initialBooking || initialBooking.pnr !== pnr) {
      loadBooking();
    }
  }, [initialBooking, pnr, loadBooking]);

  const handleCancel = async (targetPnr) => {
    setCancelling(true);
    setError('');
    setActionMessage('');
    try {
      const updated = await cancelBooking(targetPnr);
      setBooking(updated);
      setActionMessage(`Booking ${updated.pnr} has been cancelled and seats have been released.`);
    } catch (err) {
      const parsed = extractApiError(err, 'Unable to cancel this booking.');
      setError(parsed.message);
    } finally {
      setCancelling(false);
    }
  };

  return (
    <section className="page-section">
      <div className="container">
        <div style={{ marginBottom: '1.25rem', display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: '0.75rem' }}>
          <Link to="/bookings" className="inline-back-link">
            <ArrowLeft size={16} />
            <span>Back to My Bookings</span>
          </Link>
          <Link to="/flights" className="btn btn-outline">
            Search More Flights
          </Link>
        </div>

        {justBooked && booking && booking.status === 'CONFIRMED' && !actionMessage && (
          <div className="alert-banner alert-success" role="status">
            <CheckCircle2 size={18} style={{ flexShrink: 0, marginTop: 1 }} />
            <span>
              Reservation confirmed! Save your PNR reference <strong>{booking.pnr}</strong>.
            </span>
          </div>
        )}

        {actionMessage && (
          <div className="alert-banner alert-success" role="status">
            <CheckCircle2 size={18} style={{ flexShrink: 0, marginTop: 1 }} />
            <span>{actionMessage}</span>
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
            <span>Loading PNR ticket {pnr}...</span>
          </div>
        )}

        {!loading && booking && (
          <PnrTicketCard
            booking={booking}
            onCancel={handleCancel}
            cancelling={cancelling}
            showDetailsLink={false}
          />
        )}
      </div>
    </section>
  );
}

import { useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Calendar,
  CalendarPlus,
  CheckCircle2,
  Download,
  MessageCircle,
  Plane,
  Ticket,
  XCircle,
} from 'lucide-react';
import { downloadBoardingPassPdf } from '../api/bookingApi';
import { buildWhatsappTicketUrl, downloadFlightCalendarEvent } from '../utils/calendarExport';
import { extractApiError } from '../utils/errorUtils';
import { formatCurrency, formatDateTime, formatDuration, formatTime } from '../utils/formatters';

export default function PnrTicketCard({
  booking,
  onCancel,
  cancelling = false,
  showDetailsLink = true,
  whatsappUrl = '',
}) {
  const [confirmingCancel, setConfirmingCancel] = useState(false);
  const [downloadingPdf, setDownloadingPdf] = useState(false);
  const [downloadError, setDownloadError] = useState('');
  const { flight } = booking;
  const isConfirmed = booking.status === 'CONFIRMED';

  const handleConfirmCancel = async () => {
    await onCancel(booking.pnr);
    setConfirmingCancel(false);
  };

  const handleDownloadPdf = async () => {
    setDownloadError('');
    setDownloadingPdf(true);
    try {
      await downloadBoardingPassPdf(booking.pnr);
    } catch (err) {
      const parsed = extractApiError(err, 'Unable to download PDF boarding pass.');
      setDownloadError(parsed.message);
    } finally {
      setDownloadingPdf(false);
    }
  };

  return (
    <article className="pnr-card">
      <div className="pnr-card-header">
        <div className="pnr-code-group">
          <span className="pnr-label">PNR Reference</span>
          <div className="pnr-code">
            <Ticket size={17} />
            <span>{booking.pnr}</span>
          </div>
        </div>

        <div className="pnr-meta-right">
          <span className={`status-badge ${isConfirmed ? 'confirmed' : 'cancelled'}`}>
            {isConfirmed ? <CheckCircle2 size={14} /> : <XCircle size={14} />}
            <span>{booking.status}</span>
          </span>
          <span className="pnr-booked-date">
            <Calendar size={14} />
            <span>Booked {formatDateTime(booking.bookedAt)}</span>
          </span>
        </div>
      </div>

      <div className="pnr-flight-strip">
        <div>
          <div className="pnr-airline">
            {flight.airlineName} · <strong>{flight.flightNumber}</strong>
          </div>
          <div className="pnr-route-line">
            <span className="pnr-airport">
              <strong>{flight.sourceCode}</strong> ({flight.sourceCity}) · {formatTime(flight.departureTime)}
            </span>
            <Plane size={15} color="#0284C7" />
            <span className="pnr-airport">
              <strong>{flight.destinationCode}</strong> ({flight.destinationCity}) · {formatTime(flight.arrivalTime)}
            </span>
          </div>
          <div className="pnr-sub-meta">
            Departure: {formatDateTime(flight.departureTime)} · Duration: {formatDuration(flight.durationMinutes)}
          </div>
        </div>

        <div className="pnr-fare-box">
          <div className="pnr-fare-total">{formatCurrency(booking.totalAmount)}</div>
          <div className="pnr-fare-breakdown">
            {booking.passengerCount} × {formatCurrency(booking.pricePerSeat)} / seat
          </div>
        </div>
      </div>

      <div className="pnr-passengers-section">
        <h3 className="pnr-section-title">Passengers ({booking.passengers?.length || 0})</h3>
        <div className="passenger-chip-grid">
          {(booking.passengers || []).map((passenger) => (
            <div key={passenger.id || `${passenger.fullName}-${passenger.seatNumber}`} className="passenger-chip">
              <div>
                <div className="passenger-chip-name">{passenger.fullName}</div>
                <div className="passenger-chip-meta">
                  Age {passenger.age} · {passenger.gender}
                </div>
              </div>
              <span className="seat-tag">Seat {passenger.seatNumber || 'TBD'}</span>
            </div>
          ))}
        </div>
      </div>

      {booking.cancelledAt && (
        <div className="pnr-cancelled-note">
          Cancelled on {formatDateTime(booking.cancelledAt)}
        </div>
      )}

      {downloadError && (
        <div className="field-error" role="alert" style={{ marginTop: '0.65rem' }}>
          {downloadError}
        </div>
      )}

      <div className="pnr-card-actions">
        {isConfirmed && (
          <>
            <button
              type="button"
              className="btn btn-secondary"
              disabled={downloadingPdf}
              onClick={handleDownloadPdf}
            >
              <Download size={16} />
              <span>{downloadingPdf ? 'Generating PDF...' : 'Download Boarding Pass (PDF)'}</span>
            </button>

            <button
              type="button"
              className="btn btn-outline"
              onClick={() => downloadFlightCalendarEvent(booking)}
            >
              <CalendarPlus size={16} />
              <span>Add to Calendar (.ics)</span>
            </button>

            <a
              href={whatsappUrl || buildWhatsappTicketUrl(booking)}
              target="_blank"
              rel="noopener noreferrer"
              className="btn btn-whatsapp"
            >
              <MessageCircle size={16} />
              <span>Send via WhatsApp</span>
            </a>
          </>
        )}

        {showDetailsLink && (
          <Link to={`/bookings/${booking.pnr}`} className="btn btn-outline">
            View PNR Ticket
          </Link>
        )}

        {isConfirmed && onCancel && !confirmingCancel && (
          <button
            type="button"
            className="btn btn-danger-outline"
            disabled={cancelling}
            onClick={() => setConfirmingCancel(true)}
          >
            Cancel Booking
          </button>
        )}

        {isConfirmed && onCancel && confirmingCancel && (
          <div className="cancel-confirm-inline">
            <span>Confirm cancellation &amp; release seats?</span>
            <button
              type="button"
              className="btn btn-danger"
              disabled={cancelling}
              onClick={handleConfirmCancel}
            >
              {cancelling ? 'Cancelling...' : 'Yes, Cancel Ticket'}
            </button>
            <button
              type="button"
              className="btn btn-outline"
              disabled={cancelling}
              onClick={() => setConfirmingCancel(false)}
            >
              Keep Booking
            </button>
          </div>
        )}
      </div>
    </article>
  );
}

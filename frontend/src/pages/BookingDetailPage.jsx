import { useCallback, useEffect, useState } from 'react';
import { Link, useLocation, useParams } from 'react-router-dom';
import {
  AlertCircle,
  ArrowLeft,
  Bell,
  CheckCircle2,
  ExternalLink,
  Mail,
  MessageCircle,
  RefreshCw,
} from 'lucide-react';
import {
  cancelBooking,
  getBookingByPnr,
  getBookingNotifications,
  resendBookingNotifications,
} from '../api/bookingApi';
import PnrTicketCard from '../components/PnrTicketCard';
import { extractApiError } from '../utils/errorUtils';
import { formatDateTime } from '../utils/formatters';

function getNotificationStatusLabel(status) {
  switch (status) {
    case 'SENT':
      return 'Sent';
    case 'READY_LINK':
      return 'WhatsApp Ready';
    case 'SIMULATED':
      return 'Preview Logged';
    case 'FAILED':
      return 'Delivery Failed';
    default:
      return status;
  }
}

export default function BookingDetailPage() {
  const { pnr } = useParams();
  const location = useLocation();
  const initialBooking = location.state?.booking || null;
  const justBooked = Boolean(location.state?.justBooked);

  const [booking, setBooking] = useState(initialBooking);
  const [notifications, setNotifications] = useState([]);
  const [expandedIds, setExpandedIds] = useState({});
  const [loading, setLoading] = useState(!initialBooking);
  const [loadingNotifications, setLoadingNotifications] = useState(false);
  const [resending, setResending] = useState(false);
  const [error, setError] = useState('');
  const [actionMessage, setActionMessage] = useState('');
  const [cancelling, setCancelling] = useState(false);

  const loadNotifications = useCallback(async () => {
    setLoadingNotifications(true);
    try {
      const list = await getBookingNotifications(pnr);
      setNotifications(Array.isArray(list) ? list : []);
    } catch {
      // Notifications panel stays optional if unavailable
    } finally {
      setLoadingNotifications(false);
    }
  }, [pnr]);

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
    loadNotifications();
  }, [initialBooking, pnr, loadBooking, loadNotifications]);

  const handleCancel = async (targetPnr) => {
    setCancelling(true);
    setError('');
    setActionMessage('');
    try {
      const updated = await cancelBooking(targetPnr);
      setBooking(updated);
      setActionMessage(`Booking ${updated.pnr} has been cancelled and seats have been released.`);
      await loadNotifications();
    } catch (err) {
      const parsed = extractApiError(err, 'Unable to cancel this booking.');
      setError(parsed.message);
    } finally {
      setCancelling(false);
    }
  };

  const handleResendNotifications = async () => {
    setResending(true);
    setError('');
    try {
      const updatedList = await resendBookingNotifications(pnr);
      setNotifications(Array.isArray(updatedList) ? updatedList : []);
      setActionMessage(`Dispatched Email & WhatsApp ticket alerts for PNR ${pnr}.`);
    } catch (err) {
      const parsed = extractApiError(err, 'Unable to resend notifications right now.');
      setError(parsed.message);
    } finally {
      setResending(false);
    }
  };

  const togglePreview = (id) => {
    setExpandedIds((prev) => ({ ...prev, [id]: !prev[id] }));
  };

  const latestWhatsappUrl =
    notifications.find((item) => item.channel === 'WHATSAPP' && item.actionUrl)?.actionUrl || '';

  return (
    <section className="page-section">
      <div className="container">
        <div
          style={{
            marginBottom: '1.25rem',
            display: 'flex',
            justifyContent: 'space-between',
            flexWrap: 'wrap',
            gap: '0.75rem',
          }}
        >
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
              Reservation confirmed! Save your PNR reference <strong>{booking.pnr}</strong> — Email
              &amp; WhatsApp confirmation details are ready below.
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
          <>
            <PnrTicketCard
              booking={booking}
              onCancel={handleCancel}
              cancelling={cancelling}
              showDetailsLink={false}
              whatsappUrl={latestWhatsappUrl}
            />

            <section className="notifications-panel" aria-label="Ticket notifications">
              <div className="notifications-panel-header">
                <div className="notifications-title-row">
                  <Bell size={18} color="#0284C7" />
                  <div>
                    <h2 className="summary-title" style={{ marginBottom: '0.15rem' }}>
                      Email &amp; WhatsApp Ticket Notifications
                    </h2>
                    <p className="page-subtitle" style={{ fontSize: '0.88rem' }}>
                      Automatic confirmation &amp; cancellation receipts dispatched for this PNR.
                    </p>
                  </div>
                </div>

                <button
                  type="button"
                  className="btn btn-outline"
                  disabled={resending || loadingNotifications}
                  onClick={handleResendNotifications}
                >
                  <RefreshCw size={15} />
                  <span>{resending ? 'Sending...' : 'Resend Email & WhatsApp'}</span>
                </button>
              </div>

              {loadingNotifications && notifications.length === 0 ? (
                <p className="page-subtitle">Loading notification receipts...</p>
              ) : notifications.length === 0 ? (
                <p className="page-subtitle">
                  No notification records yet. Click &ldquo;Resend Email &amp; WhatsApp&rdquo; to
                  generate your confirmation alerts.
                </p>
              ) : (
                <div className="notification-grid">
                  {notifications.slice(0, 4).map((item) => {
                    const isEmail = item.channel === 'EMAIL';
                    const isExpanded = Boolean(expandedIds[item.id]);
                    return (
                      <article key={item.id} className="notification-card">
                        <div className="notification-card-top">
                          <div className="notification-channel">
                            {isEmail ? (
                              <Mail size={16} color="#0284C7" />
                            ) : (
                              <MessageCircle size={16} color="#16A34A" />
                            )}
                            <strong>{isEmail ? 'Email Alert' : 'WhatsApp Alert'}</strong>
                          </div>

                          <span
                            className={`notification-status-pill status-${item.status.toLowerCase()}`}
                          >
                            {getNotificationStatusLabel(item.status)}
                          </span>
                        </div>

                        <div className="notification-meta">
                          <div>
                            <strong>To:</strong> {item.recipient}
                          </div>
                          <div>
                            <strong>Subject:</strong> {item.subject}
                          </div>
                          {item.createdAt && (
                            <div className="notification-time">
                              {formatDateTime(item.createdAt)}
                            </div>
                          )}
                        </div>

                        {isExpanded && (
                          <pre className="notification-preview-box">{item.messagePreview}</pre>
                        )}

                        <div className="notification-card-actions">
                          <button
                            type="button"
                            className="inline-refresh-btn"
                            onClick={() => togglePreview(item.id)}
                          >
                            <span>{isExpanded ? 'Hide Message Preview' : 'View Message Preview'}</span>
                          </button>

                          {!isEmail && item.actionUrl && (
                            <a
                              href={item.actionUrl}
                              target="_blank"
                              rel="noopener noreferrer"
                              className="btn btn-whatsapp btn-sm"
                            >
                              <ExternalLink size={14} />
                              <span>Open WhatsApp Ticket</span>
                            </a>
                          )}
                        </div>
                      </article>
                    );
                  })}
                </div>
              )}
            </section>
          </>
        )}
      </div>
    </section>
  );
}

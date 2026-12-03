import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  AlertCircle,
  BellRing,
  CheckCircle2,
  ExternalLink,
  Plane,
  Trash2,
  TrendingDown,
  Users,
} from 'lucide-react';
import { getMyFlightWatches, removeFlightWatch } from '../api/flightWatchApi';
import { extractApiError } from '../utils/errorUtils';
import { formatCurrency, formatDateTime } from '../utils/formatters';

export default function AlertsPage() {
  const navigate = useNavigate();
  const [watches, setWatches] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [statusMessage, setStatusMessage] = useState('');

  const loadWatches = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await getMyFlightWatches();
      setWatches(Array.isArray(data) ? data : []);
    } catch (err) {
      const parsed = extractApiError(err, 'Unable to load your fare alerts and waitlists.');
      setError(parsed.message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadWatches();
  }, [loadWatches]);

  const handleRemove = async (watchId) => {
    setError('');
    setStatusMessage('');
    try {
      await removeFlightWatch(watchId);
      setWatches((prev) => prev.filter((item) => item.id !== watchId));
      setStatusMessage('Removed flight alert.');
    } catch (err) {
      const parsed = extractApiError(err, 'Unable to remove alert.');
      setError(parsed.message);
    }
  };

  const triggeredCount = watches.filter((w) => w.status === 'TRIGGERED').length;

  return (
    <section className="page-section">
      <div className="container">
        <div className="page-header-row">
          <div>
            <h1 className="page-title">Fare Drop Alerts &amp; Waitlist</h1>
            <p className="page-subtitle">
              Automatic Email &amp; WhatsApp alerts when tracked fares drop or sold-out seats reopen.
            </p>
          </div>
          <Link to="/flights" className="btn btn-primary">
            <Plane size={16} />
            <span>Browse Flights to Watch</span>
          </Link>
        </div>

        {triggeredCount > 0 && (
          <div className="alert-banner alert-success" role="status" style={{ marginBottom: '1rem' }}>
            <CheckCircle2 size={18} style={{ flexShrink: 0, marginTop: 1 }} />
            <span>
              <strong>{triggeredCount}</strong> flight{' '}
              {triggeredCount === 1 ? 'alert has' : 'alerts have'} triggered! Book now before
              seats or fares change.
            </span>
          </div>
        )}

        {statusMessage && (
          <div className="alert-banner alert-success" role="status" style={{ marginBottom: '1rem' }}>
            <CheckCircle2 size={18} style={{ flexShrink: 0, marginTop: 1 }} />
            <span>{statusMessage}</span>
          </div>
        )}

        {error && (
          <div className="alert-banner alert-error" role="alert" style={{ marginBottom: '1rem' }}>
            <AlertCircle size={18} style={{ flexShrink: 0, marginTop: 1 }} />
            <span>{error}</span>
          </div>
        )}

        {loading && (
          <div className="loading-screen" role="status" aria-live="polite">
            <div className="spinner" />
            <span>Loading your fare watches &amp; waitlists...</span>
          </div>
        )}

        {!loading && watches.length === 0 && (
          <div className="empty-state-card">
            <BellRing size={34} color="#0284C7" />
            <h3>No fare alerts or waitlists yet</h3>
            <p>
              Open Search Flights and click <strong>Watch Fare</strong> on any scheduled route, or{' '}
              <strong>Join Waitlist</strong> when a flight is sold out.
            </p>
            <Link to="/flights" className="btn btn-primary">
              Explore Flights
            </Link>
          </div>
        )}

        {!loading && watches.length > 0 && (
          <div className="alerts-grid">
            {watches.map((watch) => {
              const { flight } = watch;
              const isFareDrop = watch.watchType === 'FARE_DROP';
              const isTriggered = watch.status === 'TRIGGERED';

              return (
                <article
                  key={watch.id}
                  className={`alert-watch-card ${isTriggered ? 'is-triggered' : ''}`}
                >
                  <div className="alert-watch-top">
                    <div className="notification-channel">
                      {isFareDrop ? (
                        <TrendingDown size={17} color="#0284C7" />
                      ) : (
                        <Users size={17} color="#F97316" />
                      )}
                      <strong>{isFareDrop ? 'Fare Drop Watch' : 'Seat Waitlist'}</strong>
                      <span className="flight-number">· {flight.flightNumber}</span>
                    </div>

                    <span className={`watch-status-pill status-${watch.status.toLowerCase()}`}>
                      {isTriggered ? 'Alert Triggered' : watch.status}
                    </span>
                  </div>

                  <div className="alert-watch-route">
                    <strong>
                      {flight.sourceCode} ({flight.sourceCity}) → {flight.destinationCode} (
                      {flight.destinationCity})
                    </strong>
                    <span>Departure: {formatDateTime(flight.departureTime)}</span>
                  </div>

                  <div className="alert-watch-metrics">
                    <div>
                      <span>Current Fare</span>
                      <strong>{formatCurrency(flight.price)}</strong>
                    </div>
                    {isFareDrop ? (
                      <>
                        <div>
                          <span>Watched At</span>
                          <strong>{formatCurrency(watch.baselinePrice)}</strong>
                        </div>
                        <div>
                          <span>Target Fare</span>
                          <strong>
                            {watch.targetPrice ? formatCurrency(watch.targetPrice) : 'Any Price Drop'}
                          </strong>
                        </div>
                      </>
                    ) : (
                      <>
                        <div>
                          <span>Seats Needed</span>
                          <strong>{watch.requiredSeats}</strong>
                        </div>
                        <div>
                          <span>Seats Now Open</span>
                          <strong>{flight.availableSeats}</strong>
                        </div>
                      </>
                    )}
                  </div>

                  {watch.alertMessage && (
                    <div className="alert-triggered-note" role="status">
                      {watch.alertMessage}
                    </div>
                  )}

                  <div className="alert-watch-actions">
                    {flight.availableSeats >= watch.requiredSeats && flight.status === 'SCHEDULED' && (
                      <button
                        type="button"
                        className="btn btn-primary btn-sm"
                        onClick={() =>
                          navigate(`/book/${flight.id}?passengers=${watch.requiredSeats}`)
                        }
                      >
                        Book Now
                      </button>
                    )}

                    {watch.actionUrl && (
                      <a
                        href={watch.actionUrl}
                        target="_blank"
                        rel="noopener noreferrer"
                        className="btn btn-whatsapp btn-sm"
                      >
                        <ExternalLink size={14} />
                        <span>Open WhatsApp Alert</span>
                      </a>
                    )}

                    <button
                      type="button"
                      className="icon-danger-btn"
                      onClick={() => handleRemove(watch.id)}
                    >
                      <Trash2 size={14} />
                      <span>Remove</span>
                    </button>
                  </div>
                </article>
              );
            })}
          </div>
        )}
      </div>
    </section>
  );
}

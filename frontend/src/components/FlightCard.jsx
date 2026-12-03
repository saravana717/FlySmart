import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { ArrowRight, BellRing, CheckCircle2, Clock, Plane } from 'lucide-react';
import { createFlightWatch } from '../api/flightWatchApi';
import { useAuth } from '../context/AuthContext';
import { extractApiError } from '../utils/errorUtils';
import {
  formatCurrency,
  formatDate,
  formatDuration,
  formatTime,
  getTimeOfDaySlot,
} from '../utils/formatters';

export default function FlightCard({ flight, passengers = 1, onSelect }) {
  const { isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  const canBook = flight.status === 'SCHEDULED' && flight.availableSeats >= passengers;
  const canJoinWaitlist = flight.status === 'SCHEDULED' && flight.availableSeats < passengers;
  const timeSlot = getTimeOfDaySlot(flight.departureTime);

  const [showWatchForm, setShowWatchForm] = useState(false);
  const [targetPrice, setTargetPrice] = useState('');
  const [savingWatch, setSavingWatch] = useState(false);
  const [watchFeedback, setWatchFeedback] = useState('');
  const [watchError, setWatchError] = useState('');

  const requireLoginRedirect = () => {
    navigate('/login', {
      state: { from: `${location.pathname}${location.search}` },
    });
  };

  const handleWatchToggle = () => {
    if (!isAuthenticated) {
      requireLoginRedirect();
      return;
    }
    setWatchError('');
    setShowWatchForm((prev) => !prev);
  };

  const handleSaveFareWatch = async (event) => {
    event.preventDefault();
    setWatchError('');
    setWatchFeedback('');
    const trimmedTarget = targetPrice.trim();
    if (trimmedTarget !== '') {
      const parsedTarget = Number(trimmedTarget);
      if (Number.isNaN(parsedTarget) || parsedTarget < 1 || parsedTarget >= Number(flight.price)) {
        setWatchError(
          `Enter a target fare below ${formatCurrency(flight.price)} (or leave blank for any drop).`
        );
        return;
      }
    }
    setSavingWatch(true);
    try {
      await createFlightWatch({
        flightId: flight.id,
        watchType: 'FARE_DROP',
        targetPrice: trimmedTarget ? Number(trimmedTarget) : undefined,
        requiredSeats: passengers,
      });
      setWatchFeedback(
        targetPrice.trim()
          ? `Fare alert active below ${formatCurrency(Number(targetPrice))}.`
          : 'Fare drop alert active for any price reduction.'
      );
      setShowWatchForm(false);
    } catch (err) {
      const parsed = extractApiError(err, 'Unable to save fare alert.');
      setWatchError(parsed.message);
    } finally {
      setSavingWatch(false);
    }
  };

  const handleJoinWaitlist = async () => {
    if (!isAuthenticated) {
      requireLoginRedirect();
      return;
    }
    setWatchError('');
    setWatchFeedback('');
    setSavingWatch(true);
    try {
      await createFlightWatch({
        flightId: flight.id,
        watchType: 'WAITLIST',
        requiredSeats: passengers,
      });
      setWatchFeedback(`Added to waitlist for ${passengers} seat(s).`);
    } catch (err) {
      const parsed = extractApiError(err, 'Unable to join waitlist.');
      setWatchError(parsed.message);
    } finally {
      setSavingWatch(false);
    }
  };

  return (
    <article className="flight-card">
      <div className="flight-card-airline">
        <div className="airline-badge">
          <Plane size={18} />
        </div>
        <div>
          <div className="airline-name">{flight.airlineName}</div>
          <div className="flight-number">{flight.flightNumber}</div>
          {timeSlot && <span className="time-slot-pill">{timeSlot} Departure</span>}
        </div>
      </div>

      <div className="flight-card-route">
        <div className="route-endpoint">
          <div className="route-time">{formatTime(flight.departureTime)}</div>
          <div className="route-code">{flight.sourceCode}</div>
          <div className="route-city">{flight.sourceCity}</div>
          <div className="route-date">{formatDate(flight.departureTime)}</div>
        </div>

        <div className="route-timeline">
          <span className="route-duration">
            <Clock size={13} />
            <span>{formatDuration(flight.durationMinutes)}</span>
          </span>
          <div className="route-line">
            <span className="route-dot" />
            <span className="route-bar" />
            <Plane size={14} className="route-plane-icon" />
            <span className="route-bar" />
            <span className="route-dot" />
          </div>
          <span className="route-nonstop">Direct</span>
        </div>

        <div className="route-endpoint right">
          <div className="route-time">{formatTime(flight.arrivalTime)}</div>
          <div className="route-code">{flight.destinationCode}</div>
          <div className="route-city">{flight.destinationCity}</div>
          <div className="route-date">{formatDate(flight.arrivalTime)}</div>
        </div>
      </div>

      <div className="flight-card-cta">
        <div className="flight-price-wrap">
          <div className="flight-price">{formatCurrency(flight.price)}</div>
          <div className="flight-price-sub">per passenger</div>
          <div
            className={`seats-pill ${
              flight.availableSeats <= 5 ? 'low' : ''
            }`}
          >
            {flight.availableSeats} of {flight.totalSeats} seats left
          </div>
        </div>

        <div className="flight-cta-buttons">
          {canBook ? (
            <>
              <button
                type="button"
                className="btn btn-primary"
                onClick={() => onSelect(flight)}
              >
                <span>Book Ticket</span>
                <ArrowRight size={16} />
              </button>

              <button
                type="button"
                className="btn btn-outline btn-sm"
                onClick={handleWatchToggle}
              >
                <BellRing size={14} />
                <span>Watch Fare</span>
              </button>
            </>
          ) : canJoinWaitlist ? (
            <button
              type="button"
              className="btn btn-secondary"
              disabled={savingWatch}
              onClick={handleJoinWaitlist}
            >
              <BellRing size={15} />
              <span>{savingWatch ? 'Joining...' : 'Join Waitlist'}</span>
            </button>
          ) : (
            <button type="button" className="btn btn-primary" disabled>
              <span>Unavailable</span>
              <ArrowRight size={16} />
            </button>
          )}
        </div>
      </div>

      {(showWatchForm || watchFeedback || watchError) && (
        <div className="flight-watch-drawer">
          {showWatchForm && (
            <form className="watch-inline-form" onSubmit={handleSaveFareWatch} noValidate>
              <label htmlFor={`watch-target-${flight.id}`} className="sort-label">
                Notify if fare drops below (optional):
              </label>
              <input
                id={`watch-target-${flight.id}`}
                type="number"
                min={1}
                max={Math.max(1, Number(flight.price) - 1)}
                step="1"
                className="form-input watch-price-input"
                placeholder={`< ${Math.round(Number(flight.price))}`}
                value={targetPrice}
                onChange={(e) => setTargetPrice(e.target.value)}
              />
              <button type="submit" className="btn btn-secondary btn-sm" disabled={savingWatch}>
                {savingWatch ? 'Saving...' : 'Save Fare Alert'}
              </button>
            </form>
          )}

          {watchFeedback && (
            <div className="watch-feedback-ok" role="status">
              <CheckCircle2 size={15} />
              <span>{watchFeedback}</span>
              <Link to="/alerts" className="inline-back-link">
                View Fare Alerts
              </Link>
            </div>
          )}

          {watchError && (
            <div className="field-error" role="alert">
              {watchError}
            </div>
          )}
        </div>
      )}
    </article>
  );
}

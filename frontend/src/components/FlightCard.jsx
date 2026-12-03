import { ArrowRight, Clock, Plane } from 'lucide-react';
import {
  formatCurrency,
  formatDate,
  formatDuration,
  formatTime,
  getTimeOfDaySlot,
} from '../utils/formatters';

export default function FlightCard({ flight, passengers = 1, onSelect }) {
  const canBook = flight.status === 'SCHEDULED' && flight.availableSeats >= passengers;
  const timeSlot = getTimeOfDaySlot(flight.departureTime);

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

        <button
          type="button"
          className="btn btn-primary"
          disabled={!canBook}
          onClick={() => onSelect(flight)}
        >
          <span>{canBook ? 'Book Ticket' : 'Unavailable'}</span>
          <ArrowRight size={16} />
        </button>
      </div>
    </article>
  );
}

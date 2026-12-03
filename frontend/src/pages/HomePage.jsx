import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ArrowRight, Plane, ShieldCheck, Sparkles, Ticket } from 'lucide-react';
import { getFlightSummary } from '../api/flightApi';
import FlightSearchForm from '../components/FlightSearchForm';
import { useAuth } from '../context/AuthContext';
import { formatCurrency, getTodayIsoDate } from '../utils/formatters';

const POPULAR_ROUTES = [
  { source: 'DEL', destination: 'BOM', label: 'New Delhi → Mumbai' },
  { source: 'BLR', destination: 'DEL', label: 'Bengaluru → New Delhi' },
  { source: 'BOM', destination: 'BLR', label: 'Mumbai → Bengaluru' },
  { source: 'MAA', destination: 'HYD', label: 'Chennai → Hyderabad' },
];

export default function HomePage() {
  const { isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const [summary, setSummary] = useState(null);
  const [quickRoute, setQuickRoute] = useState({
    source: 'DEL',
    destination: 'BOM',
    date: getTodayIsoDate(),
    passengers: 1,
  });

  useEffect(() => {
    let active = true;
    getFlightSummary()
      .then((data) => {
        if (active) setSummary(data);
      })
      .catch(() => {
        // Optional live stats strip; home search remains usable even if backend is offline
      });
    return () => {
      active = false;
    };
  }, []);

  const handleSearch = ({ source, destination, date, passengers }) => {
    const params = new URLSearchParams({
      source,
      destination,
      date,
      passengers: String(passengers),
    });
    navigate(`/flights?${params.toString()}`);
  };

  return (
    <div>
      <section className="hero-banner">
        <div className="container">
          <div className="hero-centered">
            <div className="hero-badge">
              <Sparkles size={15} />
              <span>FlySmart — Smart Airline Reservations</span>
            </div>
            <h1 className="hero-title">
              Book Smarter. Fly Further With Instant PNR Confirmation.
            </h1>
            <p className="hero-subtitle">
              Search scheduled flights by route and date, lock in transparent fares, receive an
              instant PNR ticket, and manage every booking in real time.
            </p>
          </div>

          <FlightSearchForm initialValues={quickRoute} onSearch={handleSearch} variant="hero" />

          <div className="popular-routes-row">
            <span className="popular-routes-label">Popular routes:</span>
            {POPULAR_ROUTES.map((route) => (
              <button
                key={`${route.source}-${route.destination}`}
                type="button"
                className="route-chip"
                onClick={() =>
                  setQuickRoute((prev) => ({
                    ...prev,
                    source: route.source,
                    destination: route.destination,
                  }))
                }
              >
                {route.label}
              </button>
            ))}
            <Link to="/flights" className="route-chip route-chip-cta">
              <span>Browse All Scheduled Flights</span>
              <ArrowRight size={14} />
            </Link>
          </div>

          {summary && summary.totalScheduledFlights > 0 && (
            <div className="network-stats-strip">
              <div className="network-stat">
                <strong>{summary.totalScheduledFlights}</strong>
                <span>Scheduled Flights</span>
              </div>
              <div className="network-stat">
                <strong>{summary.uniqueRoutes}</strong>
                <span>Active Routes</span>
              </div>
              <div className="network-stat">
                <strong>{summary.totalAvailableSeats}</strong>
                <span>Available Seats</span>
              </div>
              <div className="network-stat">
                <strong>
                  {formatCurrency(summary.minPrice)} – {formatCurrency(summary.maxPrice)}
                </strong>
                <span>Fare Rates (Avg {formatCurrency(summary.averagePrice)})</span>
              </div>
            </div>
          )}
        </div>
      </section>

      <section className="section-block">
        <div className="container card-grid-3">
          <article className="info-card">
            <div className="info-card-icon">
              <Plane size={20} />
            </div>
            <h3>Live Seat Availability</h3>
            <p>
              Search scheduled flights with real-time seat inventory, visual cabin seat selection,
              and flexible sorting by departure time or fare.
            </p>
          </article>

          <article className="info-card">
            <div className="info-card-icon">
              <Ticket size={20} />
            </div>
            <h3>Instant Unique PNR &amp; PDF</h3>
            <p>
              Every reservation receives a unique FlySmart PNR code, locked-in fare rate per seat,
              and downloadable PDF boarding pass.
            </p>
          </article>

          <article className="info-card">
            <div className="info-card-icon">
              <ShieldCheck size={20} />
            </div>
            <h3>Self-Service Management</h3>
            <p>
              {isAuthenticated ? (
                <>
                  View your full itinerary history or cancel upcoming tickets anytime from{' '}
                  <Link to="/bookings" className="inline-link">
                    My Bookings
                  </Link>
                  .
                </>
              ) : (
                <>
                  <Link to="/register" className="inline-link">
                    Create an account
                  </Link>{' '}
                  or{' '}
                  <Link to="/login" className="inline-link">
                    sign in
                  </Link>{' '}
                  to book tickets and manage your PNR history.
                </>
              )}
            </p>
          </article>
        </div>
      </section>
    </div>
  );
}

import { useCallback, useEffect, useMemo, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { AlertCircle, ArrowUpDown, ChevronLeft, ChevronRight, PlaneTakeoff } from 'lucide-react';
import { searchFlights } from '../api/flightApi';
import FlightCard from '../components/FlightCard';
import FlightSearchForm from '../components/FlightSearchForm';
import { extractApiError } from '../utils/errorUtils';
import { getTodayIsoDate } from '../utils/formatters';

export default function SearchFlightsPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const navigate = useNavigate();

  const source = searchParams.get('source') || '';
  const destination = searchParams.get('destination') || '';
  const date = searchParams.get('date') || getTodayIsoDate();
  const passengers = Number(searchParams.get('passengers') || 1);
  const page = Number(searchParams.get('page') || 0);
  const sortBy = searchParams.get('sortBy') || 'departureTime';
  const sortDir = searchParams.get('sortDir') || 'asc';

  const hasSearchQuery = Boolean(source && destination && date);

  const [results, setResults] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  const initialFormValues = useMemo(
    () => ({
      source: source || 'DEL',
      destination: destination || 'BOM',
      date,
      passengers,
    }),
    [source, destination, date, passengers]
  );

  const loadFlights = useCallback(async () => {
    if (!hasSearchQuery) {
      setResults(null);
      return;
    }

    setLoading(true);
    setError('');
    try {
      const data = await searchFlights({
        source,
        destination,
        date,
        passengers,
        page,
        size: 6,
        sortBy,
        sortDir,
      });
      setResults(data);
    } catch (err) {
      const parsed = extractApiError(err, 'Unable to search flights right now.');
      setError(parsed.message);
      setResults(null);
    } finally {
      setLoading(false);
    }
  }, [hasSearchQuery, source, destination, date, passengers, page, sortBy, sortDir]);

  useEffect(() => {
    loadFlights();
  }, [loadFlights]);

  const handleNewSearch = ({ source: s, destination: d, date: dt, passengers: p }) => {
    setSearchParams({
      source: s,
      destination: d,
      date: dt,
      passengers: String(p),
      page: '0',
      sortBy,
      sortDir,
    });
  };

  const handleSortChange = (event) => {
    const [nextSortBy, nextSortDir] = event.target.value.split(':');
    setSearchParams({
      source,
      destination,
      date,
      passengers: String(passengers),
      page: '0',
      sortBy: nextSortBy,
      sortDir: nextSortDir,
    });
  };

  const handlePageChange = (nextPage) => {
    setSearchParams({
      source,
      destination,
      date,
      passengers: String(passengers),
      page: String(nextPage),
      sortBy,
      sortDir,
    });
  };

  const handleBookFlight = (flight) => {
    navigate(`/book/${flight.id}?passengers=${passengers}`);
  };

  return (
    <section className="page-section">
      <div className="container">
        <div className="page-header-block">
          <h1 className="page-title">Search Flights</h1>
          <p className="page-subtitle">
            Compare schedules, seat availability, and fares across FlySmart routes.
          </p>
        </div>

        <FlightSearchForm
          initialValues={initialFormValues}
          onSearch={handleNewSearch}
          variant="bar"
        />

        {error && (
          <div className="alert-banner alert-error" role="alert" style={{ marginTop: '1.25rem' }}>
            <AlertCircle size={18} style={{ flexShrink: 0, marginTop: 1 }} />
            <span>{error}</span>
          </div>
        )}

        {!hasSearchQuery && (
          <div className="empty-state-card">
            <PlaneTakeoff size={36} color="#0284C7" />
            <h2>Where would you like to fly?</h2>
            <p>
              Enter your origin, destination airport code, departure date, and passenger count above
              to browse available flights.
            </p>
          </div>
        )}

        {hasSearchQuery && loading && (
          <div className="loading-screen" role="status" aria-live="polite">
            <div className="spinner" />
            <span>Searching available FlySmart flights...</span>
          </div>
        )}

        {hasSearchQuery && !loading && results && (
          <div className="results-section">
            <div className="results-toolbar">
              <div className="results-summary">
                <strong>{results.totalElements}</strong>{' '}
                {results.totalElements === 1 ? 'flight' : 'flights'} found for{' '}
                <strong>
                  {source.toUpperCase()} → {destination.toUpperCase()}
                </strong>{' '}
                on <strong>{date}</strong> ({passengers}{' '}
                {passengers === 1 ? 'passenger' : 'passengers'})
              </div>

              <div className="sort-control">
                <ArrowUpDown size={15} />
                <label htmlFor="flight-sort" className="sort-label">
                  Sort by:
                </label>
                <select
                  id="flight-sort"
                  className="sort-select"
                  value={`${sortBy}:${sortDir}`}
                  onChange={handleSortChange}
                >
                  <option value="departureTime:asc">Departure (Earliest)</option>
                  <option value="departureTime:desc">Departure (Latest)</option>
                  <option value="price:asc">Price (Low to High)</option>
                  <option value="price:desc">Price (High to Low)</option>
                  <option value="availableSeats:desc">Most Seats Available</option>
                </select>
              </div>
            </div>

            {results.content.length === 0 ? (
              <div className="empty-state-card">
                <PlaneTakeoff size={34} color="#64748b" />
                <h2>No matching flights found</h2>
                <p>
                  Try searching a different date, reversing the route, or adjusting passenger count.
                </p>
              </div>
            ) : (
              <div className="flight-list">
                {results.content.map((flight) => (
                  <FlightCard
                    key={flight.id}
                    flight={flight}
                    passengers={passengers}
                    onSelect={handleBookFlight}
                  />
                ))}
              </div>
            )}

            {results.totalPages > 1 && (
              <div className="pagination-bar">
                <button
                  type="button"
                  className="btn btn-outline"
                  disabled={results.first}
                  onClick={() => handlePageChange(results.page - 1)}
                >
                  <ChevronLeft size={16} />
                  <span>Previous</span>
                </button>
                <span className="pagination-info">
                  Page {results.page + 1} of {results.totalPages}
                </span>
                <button
                  type="button"
                  className="btn btn-outline"
                  disabled={results.last}
                  onClick={() => handlePageChange(results.page + 1)}
                >
                  <span>Next</span>
                  <ChevronRight size={16} />
                </button>
              </div>
            )}
          </div>
        )}
      </div>
    </section>
  );
}

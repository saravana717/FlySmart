import { useCallback, useEffect, useMemo, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import {
  AlertCircle,
  ArrowUpDown,
  ChevronLeft,
  ChevronRight,
  IndianRupee,
  PlaneTakeoff,
  RotateCcw,
} from 'lucide-react';
import { browseFlights, getFlightSummary, searchFlights } from '../api/flightApi';
import FlightCard from '../components/FlightCard';
import FlightSearchForm from '../components/FlightSearchForm';
import { extractApiError } from '../utils/errorUtils';
import { formatCurrency, getTodayIsoDate } from '../utils/formatters';

export default function SearchFlightsPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const navigate = useNavigate();

  const source = searchParams.get('source') || '';
  const destination = searchParams.get('destination') || '';
  const date = searchParams.get('date') || '';
  const passengers = Number(searchParams.get('passengers') || 1);
  const maxPrice = searchParams.get('maxPrice') || '';
  const page = Number(searchParams.get('page') || 0);
  const sortBy = searchParams.get('sortBy') || 'departureTime';
  const sortDir = searchParams.get('sortDir') || 'asc';

  const hasExactSearch = Boolean(source && destination && date);

  const [results, setResults] = useState(null);
  const [summary, setSummary] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  const initialFormValues = useMemo(
    () => ({
      source: source || 'DEL',
      destination: destination || 'BOM',
      date: date || getTodayIsoDate(),
      passengers,
    }),
    [source, destination, date, passengers]
  );

  useEffect(() => {
    let active = true;
    getFlightSummary()
      .then((data) => {
        if (active) setSummary(data);
      })
      .catch(() => {});
    return () => {
      active = false;
    };
  }, []);

  const loadFlights = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = hasExactSearch
        ? await searchFlights({
            source,
            destination,
            date,
            passengers,
            page,
            size: 6,
            sortBy,
            sortDir,
          })
        : await browseFlights({
            ...(maxPrice ? { maxPrice: Number(maxPrice) } : {}),
            page,
            size: 6,
            sortBy,
            sortDir,
          });
      setResults(data);
    } catch (err) {
      const parsed = extractApiError(err, 'Unable to load flights right now.');
      setError(parsed.message);
      setResults(null);
    } finally {
      setLoading(false);
    }
  }, [hasExactSearch, source, destination, date, passengers, maxPrice, page, sortBy, sortDir]);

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
    const next = Object.fromEntries(searchParams.entries());
    setSearchParams({
      ...next,
      page: '0',
      sortBy: nextSortBy,
      sortDir: nextSortDir,
    });
  };

  const handleMaxPriceChange = (event) => {
    const val = event.target.value;
    const next = {
      page: '0',
      sortBy,
      sortDir,
    };
    if (val) {
      next.maxPrice = val;
    }
    setSearchParams(next);
  };

  const handleResetToAll = () => {
    setSearchParams({});
  };

  const handlePageChange = (nextPage) => {
    const next = Object.fromEntries(searchParams.entries());
    setSearchParams({
      ...next,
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
        <div className="page-header-row">
          <div>
            <h1 className="page-title">
              {hasExactSearch ? 'Search Results' : 'Flight Schedule & Fare Directory'}
            </h1>
            <p className="page-subtitle">
              Compare departure &amp; arrival timings, seat availability, and fare rates across
              FlySmart routes.
            </p>
          </div>

          {(hasExactSearch || maxPrice) && (
            <button type="button" className="btn btn-outline" onClick={handleResetToAll}>
              <RotateCcw size={15} />
              <span>View All Scheduled Flights</span>
            </button>
          )}
        </div>

        {summary && summary.totalScheduledFlights > 0 && (
          <div className="schedule-summary-bar">
            <div className="schedule-stat">
              <span className="schedule-stat-label">Scheduled Flights</span>
              <strong>{summary.totalScheduledFlights}</strong>
            </div>
            <div className="schedule-stat">
              <span className="schedule-stat-label">Active Routes</span>
              <strong>{summary.uniqueRoutes}</strong>
            </div>
            <div className="schedule-stat">
              <span className="schedule-stat-label">Lowest Fare</span>
              <strong>{formatCurrency(summary.minPrice)}</strong>
            </div>
            <div className="schedule-stat">
              <span className="schedule-stat-label">Highest Fare</span>
              <strong>{formatCurrency(summary.maxPrice)}</strong>
            </div>
            <div className="schedule-stat">
              <span className="schedule-stat-label">Average Fare</span>
              <strong>{formatCurrency(summary.averagePrice)}</strong>
            </div>
          </div>
        )}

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

        {loading && (
          <div className="loading-screen" role="status" aria-live="polite">
            <div className="spinner" />
            <span>Loading FlySmart flight schedule...</span>
          </div>
        )}

        {!loading && results && (
          <div className="results-section">
            <div className="results-toolbar">
              <div className="results-summary">
                {hasExactSearch ? (
                  <>
                    <strong>{results.totalElements}</strong>{' '}
                    {results.totalElements === 1 ? 'flight' : 'flights'} found for{' '}
                    <strong>
                      {source.toUpperCase()} → {destination.toUpperCase()}
                    </strong>{' '}
                    on <strong>{date}</strong> ({passengers}{' '}
                    {passengers === 1 ? 'passenger' : 'passengers'})
                  </>
                ) : (
                  <>
                    Showing <strong>{results.totalElements}</strong> upcoming scheduled{' '}
                    {results.totalElements === 1 ? 'flight' : 'flights'}
                    {maxPrice ? ` under ${formatCurrency(Number(maxPrice))}` : ''}
                  </>
                )}
              </div>

              <div className="toolbar-controls-group">
                {!hasExactSearch && (
                  <div className="sort-control">
                    <IndianRupee size={15} />
                    <label htmlFor="flight-max-price" className="sort-label">
                      Max Fare:
                    </label>
                    <select
                      id="flight-max-price"
                      className="sort-select"
                      value={maxPrice}
                      onChange={handleMaxPriceChange}
                    >
                      <option value="">All Fares</option>
                      <option value="3500">Up to ₹3,500</option>
                      <option value="5000">Up to ₹5,000</option>
                      <option value="6500">Up to ₹6,500</option>
                    </select>
                  </div>
                )}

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
                    <option value="arrivalTime:asc">Arrival (Earliest)</option>
                    <option value="price:asc">Price (Low to High)</option>
                    <option value="price:desc">Price (High to Low)</option>
                    <option value="availableSeats:desc">Most Seats Available</option>
                  </select>
                </div>
              </div>
            </div>

            {results.content.length === 0 ? (
              <div className="empty-state-card">
                <PlaneTakeoff size={34} color="#64748b" />
                <h2>No matching flights found</h2>
                <p>
                  Try searching a different date, widening the fare filter, or browsing all
                  scheduled flights.
                </p>
                <button type="button" className="btn btn-primary" onClick={handleResetToAll}>
                  Browse All Scheduled Flights
                </button>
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

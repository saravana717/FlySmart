import { useEffect, useState } from 'react';
import { ArrowLeftRight, Calendar, MapPin, Search, Users } from 'lucide-react';
import { getTodayIsoDate } from '../utils/formatters';

export default function FlightSearchForm({
  initialValues,
  onSearch,
  variant = 'hero',
}) {
  const [source, setSource] = useState(initialValues?.source || '');
  const [destination, setDestination] = useState(initialValues?.destination || '');
  const [date, setDate] = useState(initialValues?.date || getTodayIsoDate());
  const [passengers, setPassengers] = useState(String(initialValues?.passengers || 1));
  const [error, setError] = useState('');

  useEffect(() => {
    if (initialValues) {
      if (initialValues.source !== undefined) setSource(initialValues.source);
      if (initialValues.destination !== undefined) setDestination(initialValues.destination);
      if (initialValues.date !== undefined) setDate(initialValues.date);
      if (initialValues.passengers !== undefined) setPassengers(String(initialValues.passengers));
    }
  }, [initialValues]);

  const handleSwap = () => {
    setSource(destination);
    setDestination(source);
  };

  const handleSubmit = (event) => {
    event.preventDefault();
    setError('');

    const normalizedSource = source.trim().toUpperCase();
    const normalizedDestination = destination.trim().toUpperCase();
    const passengerNum = Number(passengers);

    if (normalizedSource.length < 3 || normalizedDestination.length < 3) {
      setError('Enter valid 3–5 letter airport codes (e.g. DEL, BOM).');
      return;
    }
    if (normalizedSource === normalizedDestination) {
      setError('Source and destination airports must be different.');
      return;
    }
    if (!date) {
      setError('Please select a departure date.');
      return;
    }
    if (!Number.isInteger(passengerNum) || passengerNum < 1 || passengerNum > 9) {
      setError('Passengers must be between 1 and 9.');
      return;
    }

    onSearch({
      source: normalizedSource,
      destination: normalizedDestination,
      date,
      passengers: passengerNum,
    });
  };

  return (
    <form
      className={`search-card ${variant === 'bar' ? 'search-card-bar' : ''}`}
      onSubmit={handleSubmit}
      noValidate
    >
      <div className="search-grid">
        <div className="form-field">
          <label htmlFor="search-source" className="form-label">
            From (Code)
          </label>
          <div className="input-icon-wrap">
            <MapPin size={16} className="input-icon" />
            <input
              id="search-source"
              type="text"
              maxLength={5}
              placeholder="DEL"
              className="form-input with-left-icon uppercase-input"
              value={source}
              onChange={(e) => setSource(e.target.value)}
            />
          </div>
        </div>

        <div className="swap-btn-col">
          <button
            type="button"
            className="swap-btn"
            aria-label="Swap source and destination"
            onClick={handleSwap}
            title="Swap airports"
          >
            <ArrowLeftRight size={16} />
          </button>
        </div>

        <div className="form-field">
          <label htmlFor="search-destination" className="form-label">
            To (Code)
          </label>
          <div className="input-icon-wrap">
            <MapPin size={16} className="input-icon" />
            <input
              id="search-destination"
              type="text"
              maxLength={5}
              placeholder="BOM"
              className="form-input with-left-icon uppercase-input"
              value={destination}
              onChange={(e) => setDestination(e.target.value)}
            />
          </div>
        </div>

        <div className="form-field">
          <label htmlFor="search-date" className="form-label">
            Departure Date
          </label>
          <div className="input-icon-wrap">
            <Calendar size={16} className="input-icon" />
            <input
              id="search-date"
              type="date"
              min={getTodayIsoDate()}
              className="form-input with-left-icon"
              value={date}
              onChange={(e) => setDate(e.target.value)}
            />
          </div>
        </div>

        <div className="form-field">
          <label htmlFor="search-passengers" className="form-label">
            Passengers
          </label>
          <div className="input-icon-wrap">
            <Users size={16} className="input-icon" />
            <select
              id="search-passengers"
              className="form-input with-left-icon"
              value={passengers}
              onChange={(e) => setPassengers(e.target.value)}
            >
              {[1, 2, 3, 4, 5, 6, 7, 8, 9].map((num) => (
                <option key={num} value={num}>
                  {num} {num === 1 ? 'Passenger' : 'Passengers'}
                </option>
              ))}
            </select>
          </div>
        </div>

        <div className="search-submit-col">
          <button type="submit" className="btn btn-primary btn-full search-submit-btn">
            <Search size={17} />
            <span>Search Flights</span>
          </button>
        </div>
      </div>

      {error && (
        <div className="field-error" role="alert" style={{ marginTop: '0.65rem' }}>
          {error}
        </div>
      )}
    </form>
  );
}

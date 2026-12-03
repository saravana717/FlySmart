import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { AlertCircle, ArrowLeft, Plus, RefreshCw, Ticket, Trash2 } from 'lucide-react';
import { createBooking } from '../api/bookingApi';
import { getFlightById, getFlightSeatMap } from '../api/flightApi';
import SeatMapSelector from '../components/SeatMapSelector';
import { useAuth } from '../context/AuthContext';
import { extractApiError } from '../utils/errorUtils';
import { formatCurrency, formatDateTime, formatDuration } from '../utils/formatters';

function createEmptyPassenger(defaultName = '') {
  return {
    fullName: defaultName,
    age: '',
    gender: 'MALE',
    seatNumber: '',
  };
}

export default function BookFlightPage() {
  const { flightId } = useParams();
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();
  const { user } = useAuth();

  const initialCount = Math.min(9, Math.max(1, Number(searchParams.get('passengers') || 1)));

  const [flight, setFlight] = useState(null);
  const [seatMap, setSeatMap] = useState(null);
  const [activePassengerIndex, setActivePassengerIndex] = useState(0);
  const [loadingFlight, setLoadingFlight] = useState(true);
  const [flightError, setFlightError] = useState('');

  const [passengers, setPassengers] = useState(() =>
    Array.from({ length: initialCount }, (_, idx) =>
      createEmptyPassenger(idx === 0 ? user?.fullName || '' : '')
    )
  );
  const [validationErrors, setValidationErrors] = useState({});
  const [submitError, setSubmitError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const loadFlight = useCallback(async () => {
    setLoadingFlight(true);
    setFlightError('');
    try {
      const [flightData, seatMapData] = await Promise.all([
        getFlightById(flightId),
        getFlightSeatMap(flightId).catch(() => null),
      ]);
      setFlight(flightData);
      setSeatMap(seatMapData);
    } catch (err) {
      const parsed = extractApiError(err, 'Unable to load selected flight.');
      setFlightError(parsed.message);
    } finally {
      setLoadingFlight(false);
    }
  }, [flightId]);

  useEffect(() => {
    loadFlight();
  }, [loadFlight]);

  useEffect(() => {
    if (user?.fullName) {
      setPassengers((prev) =>
        prev.map((item, idx) =>
          idx === 0 && !item.fullName.trim() ? { ...item, fullName: user.fullName } : item
        )
      );
    }
  }, [user?.fullName]);

  const maxAllowedPassengers = flight ? Math.min(9, flight.availableSeats) : 9;

  const handlePassengerChange = (index, field, value) => {
    const fieldKeyMap = {
      fullName: `name_${index}`,
      age: `age_${index}`,
      gender: `gender_${index}`,
    };
    const errorKey = fieldKeyMap[field];
    if (errorKey && validationErrors[errorKey]) {
      setValidationErrors((prev) => {
        const next = { ...prev };
        delete next[errorKey];
        return next;
      });
    }
    if (submitError) {
      setSubmitError('');
    }
    setPassengers((prev) =>
      prev.map((item, idx) => (idx === index ? { ...item, [field]: value } : item))
    );
  };

  const handleAddPassenger = () => {
    if (passengers.length >= maxAllowedPassengers) return;
    setPassengers((prev) => [...prev, createEmptyPassenger()]);
  };

  const handleRemovePassenger = (index) => {
    if (passengers.length <= 1) return;
    setPassengers((prev) => prev.filter((_, idx) => idx !== index));
    setActivePassengerIndex((prevIdx) => Math.max(0, prevIdx >= index ? prevIdx - 1 : prevIdx));
  };

  const validate = () => {
    const errors = {};
    let firstFieldId = null;
    let firstMessage = '';

    passengers.forEach((p, idx) => {
      const name = p.fullName.trim();
      const ageNum = Number(p.age);
      if (name.length < 2 || name.length > 100) {
        errors[`name_${idx}`] = 'Full name must be 2 to 100 characters.';
        if (!firstFieldId) {
          firstFieldId = `p-name-${idx}`;
          firstMessage = `Passenger ${idx + 1}: Full name must be 2 to 100 characters.`;
        }
      }
      if (p.age === '' || !Number.isInteger(ageNum) || ageNum < 0 || ageNum > 120) {
        errors[`age_${idx}`] = 'Age must be a whole number between 0 and 120.';
        if (!firstFieldId) {
          firstFieldId = `p-age-${idx}`;
          firstMessage = `Passenger ${idx + 1}: Please enter a valid age (0–120).`;
        }
      }
      if (!p.gender) {
        errors[`gender_${idx}`] = 'Select a gender.';
        if (!firstFieldId) {
          firstFieldId = `p-gender-${idx}`;
          firstMessage = `Passenger ${idx + 1}: Select a gender.`;
        }
      }
    });

    setValidationErrors(errors);
    return { valid: Object.keys(errors).length === 0, firstFieldId, firstMessage };
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    setSubmitError('');
    const { valid, firstFieldId, firstMessage } = validate();
    if (!valid || !flight) {
      if (!valid) {
        setSubmitError(firstMessage || 'Please complete all required passenger details above.');
        if (firstFieldId) {
          const el = document.getElementById(firstFieldId);
          el?.scrollIntoView?.({ behavior: 'smooth', block: 'center' });
          el?.focus?.();
        }
      }
      return;
    }

    setSubmitting(true);
    try {
      const booking = await createBooking({
        flightId: flight.id,
        passengers: passengers.map((p) => {
          const entry = {
            fullName: p.fullName.trim(),
            age: Number(p.age),
            gender: p.gender,
          };
          if (p.seatNumber) {
            entry.seatNumber = p.seatNumber;
          }
          return entry;
        }),
      });
      navigate(`/bookings/${booking.pnr}`, {
        replace: true,
        state: { booking, justBooked: true },
      });
    } catch (err) {
      const parsed = extractApiError(err, 'Unable to complete booking.');
      setSubmitError(parsed.message);
    } finally {
      setSubmitting(false);
    }
  };

  if (loadingFlight) {
    return (
      <div className="loading-screen" role="status" aria-live="polite">
        <div className="spinner" />
        <span>Loading flight details...</span>
      </div>
    );
  }

  if (flightError || !flight) {
    return (
      <section className="page-section">
        <div className="container">
          <div className="alert-banner alert-error" role="alert">
            <AlertCircle size={18} />
            <span>{flightError || 'Flight not found.'}</span>
          </div>
          <Link to="/flights" className="btn btn-outline">
            <ArrowLeft size={16} />
            <span>Back to Search</span>
          </Link>
        </div>
      </section>
    );
  }

  const totalFare = Number(flight.price) * passengers.length;
  const isFlightBookable =
    flight.status === 'SCHEDULED' && flight.availableSeats >= passengers.length;

  return (
    <section className="page-section">
      <div className="container">
        <div style={{ marginBottom: '1.25rem' }}>
          <Link to="/flights" className="inline-back-link">
            <ArrowLeft size={16} />
            <span>Back to Flight Results</span>
          </Link>
        </div>

        <div className="booking-layout">
          <div className="booking-form-card">
            <div className="booking-card-header">
              <div>
                <h1 className="page-title" style={{ fontSize: '1.5rem' }}>
                  Traveler Details
                </h1>
                <p className="page-subtitle">
                  Enter passenger details exactly as on government-issued ID.
                </p>
              </div>
              <button
                type="button"
                className="btn btn-outline"
                disabled={passengers.length >= maxAllowedPassengers}
                onClick={handleAddPassenger}
              >
                <Plus size={16} />
                <span>Add Passenger</span>
              </button>
            </div>

            <form className="form-stack" onSubmit={handleSubmit} noValidate>
              {passengers.map((passenger, index) => (
                <div key={index} className="passenger-form-box">
                  <div className="passenger-box-header">
                    <strong>Passenger {index + 1}</strong>
                    {passengers.length > 1 && (
                      <button
                        type="button"
                        className="icon-danger-btn"
                        aria-label={`Remove passenger ${index + 1}`}
                        onClick={() => handleRemovePassenger(index)}
                      >
                        <Trash2 size={15} />
                        <span>Remove</span>
                      </button>
                    )}
                  </div>

                  <div className="passenger-fields-grid">
                    <div className="form-field">
                      <label htmlFor={`p-name-${index}`} className="form-label">
                        Full Name
                      </label>
                      <input
                        id={`p-name-${index}`}
                        type="text"
                        className={`form-input ${validationErrors[`name_${index}`] ? 'has-error' : ''}`}
                        placeholder="Full name"
                        value={passenger.fullName}
                        onChange={(e) => handlePassengerChange(index, 'fullName', e.target.value)}
                      />
                      {validationErrors[`name_${index}`] && (
                        <span className="field-error">{validationErrors[`name_${index}`]}</span>
                      )}
                    </div>

                    <div className="form-field">
                      <label htmlFor={`p-age-${index}`} className="form-label">
                        Age
                      </label>
                      <input
                        id={`p-age-${index}`}
                        type="number"
                        min={0}
                        max={120}
                        className={`form-input ${validationErrors[`age_${index}`] ? 'has-error' : ''}`}
                        placeholder="28"
                        value={passenger.age}
                        onChange={(e) => handlePassengerChange(index, 'age', e.target.value)}
                      />
                      {validationErrors[`age_${index}`] && (
                        <span className="field-error">{validationErrors[`age_${index}`]}</span>
                      )}
                    </div>

                    <div className="form-field">
                      <label htmlFor={`p-gender-${index}`} className="form-label">
                        Gender
                      </label>
                      <select
                        id={`p-gender-${index}`}
                        className={`form-input ${validationErrors[`gender_${index}`] ? 'has-error' : ''}`}
                        value={passenger.gender}
                        onChange={(e) => handlePassengerChange(index, 'gender', e.target.value)}
                      >
                        <option value="MALE">Male</option>
                        <option value="FEMALE">Female</option>
                        <option value="OTHER">Other</option>
                      </select>
                      {validationErrors[`gender_${index}`] && (
                        <span className="field-error">{validationErrors[`gender_${index}`]}</span>
                      )}
                    </div>
                  </div>
                </div>
              ))}

              <SeatMapSelector
                seatMap={seatMap}
                passengers={passengers}
                activePassengerIndex={activePassengerIndex}
                onSelectActivePassenger={setActivePassengerIndex}
                onAssignSeat={(idx, seat) => handlePassengerChange(idx, 'seatNumber', seat)}
              />

              {!isFlightBookable && (
                <div className="alert-banner alert-error" role="alert">
                  <AlertCircle size={18} style={{ flexShrink: 0, marginTop: 1 }} />
                  <span>
                    This flight cannot currently be booked ({flight.status}, {flight.availableSeats} seats left).
                  </span>
                </div>
              )}

              {submitError && (
                <div className="alert-banner alert-error" role="alert">
                  <AlertCircle size={18} style={{ flexShrink: 0, marginTop: 1 }} />
                  <div style={{ flex: 1 }}>
                    <div>{submitError}</div>
                    <button
                      type="button"
                      className="inline-refresh-btn"
                      onClick={loadFlight}
                    >
                      <RefreshCw size={13} />
                      <span>Refresh seat availability</span>
                    </button>
                  </div>
                </div>
              )}

              <button
                type="submit"
                className="btn btn-primary btn-full"
                disabled={submitting || !isFlightBookable}
              >
                <Ticket size={17} />
                <span>
                  {submitting
                    ? 'Confirming Reservation...'
                    : `Confirm Booking · ${formatCurrency(totalFare)}`}
                </span>
              </button>
            </form>
          </div>

          <aside className="booking-summary-card">
            <h2 className="summary-title">Flight &amp; Fare Summary</h2>

            <div className="summary-route-banner">
              <div className="summary-flight-num">
                {flight.airlineName} · {flight.flightNumber}
              </div>
              <div className="summary-codes">
                {flight.sourceCode} → {flight.destinationCode}
              </div>
              <div className="summary-cities">
                {flight.sourceCity} to {flight.destinationCity}
              </div>
            </div>

            <dl className="summary-dl">
              <div>
                <dt>Departure</dt>
                <dd>{formatDateTime(flight.departureTime)}</dd>
              </div>
              <div>
                <dt>Arrival</dt>
                <dd>{formatDateTime(flight.arrivalTime)}</dd>
              </div>
              <div>
                <dt>Duration</dt>
                <dd>{formatDuration(flight.durationMinutes)}</dd>
              </div>
              <div>
                <dt>Seats Available</dt>
                <dd>{flight.availableSeats}</dd>
              </div>
              <div>
                <dt>Fare per Seat</dt>
                <dd>{formatCurrency(flight.price)}</dd>
              </div>
              <div>
                <dt>Passengers</dt>
                <dd>{passengers.length}</dd>
              </div>
            </dl>

            <div className="summary-total-row">
              <span>Total Payable</span>
              <strong>{formatCurrency(totalFare)}</strong>
            </div>
          </aside>
        </div>
      </div>
    </section>
  );
}

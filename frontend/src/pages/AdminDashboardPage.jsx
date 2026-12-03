import { useCallback, useEffect, useState } from 'react';
import {
  AlertCircle,
  BarChart3,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  Edit3,
  IndianRupee,
  Plane,
  Plus,
  ShieldCheck,
  Ticket,
  Trash2,
  X,
} from 'lucide-react';
import {
  createAdminFlight,
  deleteAdminFlight,
  getAdminAnalytics,
  getAdminFlights,
  updateAdminFlight,
} from '../api/adminFlightApi';
import { useAuth } from '../context/AuthContext';
import { extractApiError } from '../utils/errorUtils';
import {
  formatCurrency,
  formatDateTime,
  toDateTimeLocalValue,
} from '../utils/formatters';

const EMPTY_FORM = {
  flightNumber: '',
  airlineName: 'FlySmart Airways',
  sourceCode: '',
  sourceCity: '',
  destinationCode: '',
  destinationCity: '',
  departureTime: '',
  arrivalTime: '',
  totalSeats: '180',
  price: '',
  status: 'SCHEDULED',
};

export default function AdminDashboardPage() {
  const { user } = useAuth();

  const [flightsPage, setFlightsPage] = useState(null);
  const [analytics, setAnalytics] = useState(null);
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [successMsg, setSuccessMsg] = useState('');

  const [modalOpen, setModalOpen] = useState(false);
  const [editingFlight, setEditingFlight] = useState(null);
  const [form, setForm] = useState(EMPTY_FORM);
  const [fieldErrors, setFieldErrors] = useState({});
  const [formError, setFormError] = useState('');
  const [saving, setSaving] = useState(false);

  const [confirmDeleteId, setConfirmDeleteId] = useState(null);
  const [deletingId, setDeletingId] = useState(null);

  const loadFlights = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [flightsData, analyticsData] = await Promise.all([
        getAdminFlights({ page, size: 8, sortBy: 'departureTime', sortDir: 'asc' }),
        getAdminAnalytics().catch(() => null),
      ]);
      setFlightsPage(flightsData);
      setAnalytics(analyticsData);
    } catch (err) {
      const parsed = extractApiError(err, 'Unable to load flights.');
      setError(parsed.message);
    } finally {
      setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    loadFlights();
  }, [loadFlights]);

  const openAddModal = () => {
    setEditingFlight(null);
    setForm(EMPTY_FORM);
    setFieldErrors({});
    setFormError('');
    setModalOpen(true);
  };

  const openEditModal = (flight) => {
    setEditingFlight(flight);
    setForm({
      flightNumber: flight.flightNumber,
      airlineName: flight.airlineName,
      sourceCode: flight.sourceCode,
      sourceCity: flight.sourceCity,
      destinationCode: flight.destinationCode,
      destinationCity: flight.destinationCity,
      departureTime: toDateTimeLocalValue(flight.departureTime),
      arrivalTime: toDateTimeLocalValue(flight.arrivalTime),
      totalSeats: String(flight.totalSeats),
      price: String(flight.price),
      status: flight.status,
    });
    setFieldErrors({});
    setFormError('');
    setModalOpen(true);
  };

  const closeModal = () => {
    setModalOpen(false);
    setEditingFlight(null);
  };

  const handleFieldChange = (field) => (event) => {
    setForm((prev) => ({ ...prev, [field]: event.target.value }));
  };

  const validateForm = () => {
    const errors = {};
    if (!form.flightNumber.trim()) errors.flightNumber = 'Flight number is required.';
    if (!form.airlineName.trim()) errors.airlineName = 'Airline name is required.';
    if (form.sourceCode.trim().length < 3) errors.sourceCode = '3–5 char airport code required.';
    if (!form.sourceCity.trim()) errors.sourceCity = 'Source city is required.';
    if (form.destinationCode.trim().length < 3) errors.destinationCode = '3–5 char airport code required.';
    if (!form.destinationCity.trim()) errors.destinationCity = 'Destination city is required.';
    if (
      form.sourceCode.trim() &&
      form.destinationCode.trim() &&
      form.sourceCode.trim().toUpperCase() === form.destinationCode.trim().toUpperCase()
    ) {
      errors.destinationCode = 'Destination must differ from source.';
    }
    if (!form.departureTime) errors.departureTime = 'Departure time is required.';
    if (!form.arrivalTime) errors.arrivalTime = 'Arrival time is required.';
    if (form.departureTime && form.arrivalTime && form.arrivalTime <= form.departureTime) {
      errors.arrivalTime = 'Arrival time must be after departure time.';
    }
    const seats = Number(form.totalSeats);
    if (!Number.isInteger(seats) || seats < 1 || seats > 900) {
      errors.totalSeats = 'Total seats must be between 1 and 900.';
    }
    const price = Number(form.price);
    if (Number.isNaN(price) || price <= 0) {
      errors.price = 'Price must be greater than zero.';
    }

    setFieldErrors(errors);
    return Object.keys(errors).length === 0;
  };

  const handleSave = async (event) => {
    event.preventDefault();
    setFormError('');
    setSuccessMsg('');
    if (!validateForm()) return;

    const payload = {
      flightNumber: form.flightNumber.trim().toUpperCase(),
      airlineName: form.airlineName.trim(),
      sourceCode: form.sourceCode.trim().toUpperCase(),
      sourceCity: form.sourceCity.trim(),
      destinationCode: form.destinationCode.trim().toUpperCase(),
      destinationCity: form.destinationCity.trim(),
      departureTime: form.departureTime.length === 16 ? `${form.departureTime}:00` : form.departureTime,
      arrivalTime: form.arrivalTime.length === 16 ? `${form.arrivalTime}:00` : form.arrivalTime,
      totalSeats: Number(form.totalSeats),
      price: Number(form.price),
      status: editingFlight ? form.status : 'SCHEDULED',
    };

    setSaving(true);
    try {
      if (editingFlight) {
        const updated = await updateAdminFlight(editingFlight.id, payload);
        setSuccessMsg(`Flight ${updated.flightNumber} updated successfully.`);
      } else {
        const created = await createAdminFlight(payload);
        setSuccessMsg(`Flight ${created.flightNumber} created successfully.`);
      }
      closeModal();
      await loadFlights();
    } catch (err) {
      const parsed = extractApiError(err, 'Unable to save flight.');
      setFormError(parsed.message);
      if (Object.keys(parsed.fieldErrors).length > 0) {
        setFieldErrors((prev) => ({ ...prev, ...parsed.fieldErrors }));
      }
    } finally {
      setSaving(false);
    }
  };

  const handleDelete = async (flightId) => {
    setDeletingId(flightId);
    setError('');
    setSuccessMsg('');
    try {
      await deleteAdminFlight(flightId);
      setConfirmDeleteId(null);
      setSuccessMsg('Flight deleted successfully.');
      await loadFlights();
    } catch (err) {
      const parsed = extractApiError(err, 'Unable to delete flight.');
      setError(parsed.message);
      setConfirmDeleteId(null);
    } finally {
      setDeletingId(null);
    }
  };

  const flights = flightsPage?.content || [];

  return (
    <section className="page-section">
      <div className="container">
        <div className="page-header-row">
          <div style={{ display: 'flex', alignItems: 'center', gap: '0.85rem' }}>
            <div className="info-card-icon" style={{ marginBottom: 0 }}>
              <ShieldCheck size={22} />
            </div>
            <div>
              <h1 className="page-title">FlySmart Admin Portal</h1>
              <p className="page-subtitle">
                Flight inventory management · Signed in as {user?.email}
              </p>
            </div>
          </div>

          <button type="button" className="btn btn-primary" onClick={openAddModal}>
            <Plus size={17} />
            <span>Add Flight</span>
          </button>
        </div>

        {analytics && (
          <div className="analytics-section">
            <div className="kpi-grid">
              <div className="kpi-card">
                <div className="kpi-header">
                  <span>Confirmed Revenue</span>
                  <IndianRupee size={17} color="#059669" />
                </div>
                <div className="kpi-value">{formatCurrency(analytics.totalConfirmedRevenue)}</div>
                <div className="kpi-sub">
                  Across {analytics.confirmedBookings} confirmed bookings
                </div>
              </div>

              <div className="kpi-card">
                <div className="kpi-header">
                  <span>Seat Occupancy</span>
                  <BarChart3 size={17} color="#0284C7" />
                </div>
                <div className="kpi-value">{analytics.occupancyRatePercent}%</div>
                <div className="kpi-sub">
                  {analytics.bookedSeats} of {analytics.totalSeatCapacity} scheduled seats booked
                </div>
              </div>

              <div className="kpi-card">
                <div className="kpi-header">
                  <span>Total Bookings</span>
                  <Ticket size={17} color="#F97316" />
                </div>
                <div className="kpi-value">{analytics.totalBookings}</div>
                <div className="kpi-sub">
                  {analytics.cancelledBookings} cancelled
                </div>
              </div>

              <div className="kpi-card">
                <div className="kpi-header">
                  <span>Active Flights</span>
                  <Plane size={17} color="#0B1F3A" />
                </div>
                <div className="kpi-value">{analytics.scheduledFlights}</div>
                <div className="kpi-sub">
                  {analytics.totalFlights} total ({analytics.cancelledFlights} cancelled)
                </div>
              </div>
            </div>

            {analytics.topRoutes && analytics.topRoutes.length > 0 && (
              <div className="top-routes-card">
                <h2 className="summary-title" style={{ marginBottom: '0.85rem' }}>
                  Top Performing Routes
                </h2>
                <div className="top-routes-list">
                  {analytics.topRoutes.map((route) => {
                    const maxRev = Number(analytics.topRoutes[0]?.revenue || 1);
                    const pct = Math.max(8, Math.round((Number(route.revenue) / maxRev) * 100));
                    return (
                      <div key={`${route.sourceCode}-${route.destinationCode}`} className="top-route-row">
                        <div className="top-route-label">
                          <strong>
                            {route.sourceCode} → {route.destinationCode}
                          </strong>
                          <span>
                            {route.bookingCount} {route.bookingCount === 1 ? 'booking' : 'bookings'}
                          </span>
                        </div>
                        <div className="top-route-bar-track">
                          <div className="top-route-bar-fill" style={{ width: `${pct}%` }} />
                        </div>
                        <div className="top-route-rev">{formatCurrency(route.revenue)}</div>
                      </div>
                    );
                  })}
                </div>
              </div>
            )}
          </div>
        )}

        {successMsg && (
          <div className="alert-banner alert-success" role="status">
            <CheckCircle2 size={18} style={{ flexShrink: 0, marginTop: 1 }} />
            <span>{successMsg}</span>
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
            <span>Loading scheduled flights...</span>
          </div>
        )}

        {!loading && flights.length === 0 && (
          <div className="empty-state-card">
            <h2>No flights configured yet</h2>
            <p>Add your first FlySmart flight schedule to make it searchable for travelers.</p>
            <button type="button" className="btn btn-primary" onClick={openAddModal}>
              <Plus size={16} />
              <span>Add First Flight</span>
            </button>
          </div>
        )}

        {!loading && flights.length > 0 && (
          <div className="admin-table-card">
            <div className="table-scroll">
              <table className="admin-table">
                <thead>
                  <tr>
                    <th>Flight</th>
                    <th>Route</th>
                    <th>Schedule</th>
                    <th>Seats</th>
                    <th>Fare</th>
                    <th>Status</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {flights.map((flight) => (
                    <tr key={flight.id}>
                      <td>
                        <strong>{flight.flightNumber}</strong>
                        <div className="table-sub">{flight.airlineName}</div>
                      </td>
                      <td>
                        <strong>
                          {flight.sourceCode} → {flight.destinationCode}
                        </strong>
                        <div className="table-sub">
                          {flight.sourceCity} to {flight.destinationCity}
                        </div>
                      </td>
                      <td>
                        <div>Dep: {formatDateTime(flight.departureTime)}</div>
                        <div className="table-sub">Arr: {formatDateTime(flight.arrivalTime)}</div>
                      </td>
                      <td>
                        {flight.availableSeats} / {flight.totalSeats}
                      </td>
                      <td>
                        <strong>{formatCurrency(flight.price)}</strong>
                      </td>
                      <td>
                        <span
                          className={`status-badge ${
                            flight.status === 'SCHEDULED'
                              ? 'confirmed'
                              : flight.status === 'CANCELLED'
                                ? 'cancelled'
                                : 'completed'
                          }`}
                        >
                          {flight.status}
                        </span>
                      </td>
                      <td>
                        {confirmDeleteId === flight.id ? (
                          <div className="table-actions-inline">
                            <button
                              type="button"
                              className="btn btn-danger btn-sm"
                              disabled={deletingId === flight.id}
                              onClick={() => handleDelete(flight.id)}
                            >
                              {deletingId === flight.id ? 'Deleting...' : 'Confirm'}
                            </button>
                            <button
                              type="button"
                              className="btn btn-outline btn-sm"
                              onClick={() => setConfirmDeleteId(null)}
                            >
                              Cancel
                            </button>
                          </div>
                        ) : (
                          <div className="table-actions-inline">
                            <button
                              type="button"
                              className="btn btn-outline btn-sm"
                              aria-label={`Edit ${flight.flightNumber}`}
                              onClick={() => openEditModal(flight)}
                            >
                              <Edit3 size={14} />
                              <span>Edit</span>
                            </button>
                            <button
                              type="button"
                              className="btn btn-danger-outline btn-sm"
                              aria-label={`Delete ${flight.flightNumber}`}
                              onClick={() => setConfirmDeleteId(flight.id)}
                            >
                              <Trash2 size={14} />
                              <span>Delete</span>
                            </button>
                          </div>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            {flightsPage && flightsPage.totalPages > 1 && (
              <div className="pagination-bar" style={{ padding: '1rem 1.25rem' }}>
                <button
                  type="button"
                  className="btn btn-outline"
                  disabled={flightsPage.first}
                  onClick={() => setPage((p) => p - 1)}
                >
                  <ChevronLeft size={16} />
                  <span>Previous</span>
                </button>
                <span className="pagination-info">
                  Page {flightsPage.page + 1} of {flightsPage.totalPages} ({flightsPage.totalElements}{' '}
                  flights)
                </span>
                <button
                  type="button"
                  className="btn btn-outline"
                  disabled={flightsPage.last}
                  onClick={() => setPage((p) => p + 1)}
                >
                  <span>Next</span>
                  <ChevronRight size={16} />
                </button>
              </div>
            )}
          </div>
        )}

        {modalOpen && (
          <div className="modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="flight-modal-title">
            <div className="modal-card">
              <div className="modal-header">
                <h2 id="flight-modal-title">
                  {editingFlight ? `Edit Flight ${editingFlight.flightNumber}` : 'Add New Flight'}
                </h2>
                <button
                  type="button"
                  className="icon-close-btn"
                  aria-label="Close modal"
                  onClick={closeModal}
                >
                  <X size={20} />
                </button>
              </div>

              {formError && (
                <div className="alert-banner alert-error" role="alert">
                  <AlertCircle size={18} />
                  <span>{formError}</span>
                </div>
              )}

              <form className="form-stack" onSubmit={handleSave} noValidate>
                <div className="modal-grid-2">
                  <div className="form-field">
                    <label htmlFor="admin-flight-number" className="form-label">
                      Flight Number
                    </label>
                    <input
                      id="admin-flight-number"
                      type="text"
                      className={`form-input uppercase-input ${fieldErrors.flightNumber ? 'has-error' : ''}`}
                      placeholder="FS101"
                      value={form.flightNumber}
                      onChange={handleFieldChange('flightNumber')}
                    />
                    {fieldErrors.flightNumber && (
                      <span className="field-error">{fieldErrors.flightNumber}</span>
                    )}
                  </div>

                  <div className="form-field">
                    <label htmlFor="admin-airline-name" className="form-label">
                      Airline Name
                    </label>
                    <input
                      id="admin-airline-name"
                      type="text"
                      className={`form-input ${fieldErrors.airlineName ? 'has-error' : ''}`}
                      value={form.airlineName}
                      onChange={handleFieldChange('airlineName')}
                    />
                    {fieldErrors.airlineName && (
                      <span className="field-error">{fieldErrors.airlineName}</span>
                    )}
                  </div>

                  <div className="form-field">
                    <label htmlFor="admin-source-code" className="form-label">
                      Source Code
                    </label>
                    <input
                      id="admin-source-code"
                      type="text"
                      maxLength={5}
                      className={`form-input uppercase-input ${fieldErrors.sourceCode ? 'has-error' : ''}`}
                      placeholder="DEL"
                      value={form.sourceCode}
                      onChange={handleFieldChange('sourceCode')}
                    />
                    {fieldErrors.sourceCode && (
                      <span className="field-error">{fieldErrors.sourceCode}</span>
                    )}
                  </div>

                  <div className="form-field">
                    <label htmlFor="admin-source-city" className="form-label">
                      Source City
                    </label>
                    <input
                      id="admin-source-city"
                      type="text"
                      className={`form-input ${fieldErrors.sourceCity ? 'has-error' : ''}`}
                      placeholder="New Delhi"
                      value={form.sourceCity}
                      onChange={handleFieldChange('sourceCity')}
                    />
                    {fieldErrors.sourceCity && (
                      <span className="field-error">{fieldErrors.sourceCity}</span>
                    )}
                  </div>

                  <div className="form-field">
                    <label htmlFor="admin-dest-code" className="form-label">
                      Destination Code
                    </label>
                    <input
                      id="admin-dest-code"
                      type="text"
                      maxLength={5}
                      className={`form-input uppercase-input ${fieldErrors.destinationCode ? 'has-error' : ''}`}
                      placeholder="BOM"
                      value={form.destinationCode}
                      onChange={handleFieldChange('destinationCode')}
                    />
                    {fieldErrors.destinationCode && (
                      <span className="field-error">{fieldErrors.destinationCode}</span>
                    )}
                  </div>

                  <div className="form-field">
                    <label htmlFor="admin-dest-city" className="form-label">
                      Destination City
                    </label>
                    <input
                      id="admin-dest-city"
                      type="text"
                      className={`form-input ${fieldErrors.destinationCity ? 'has-error' : ''}`}
                      placeholder="Mumbai"
                      value={form.destinationCity}
                      onChange={handleFieldChange('destinationCity')}
                    />
                    {fieldErrors.destinationCity && (
                      <span className="field-error">{fieldErrors.destinationCity}</span>
                    )}
                  </div>

                  <div className="form-field">
                    <label htmlFor="admin-departure" className="form-label">
                      Departure Time
                    </label>
                    <input
                      id="admin-departure"
                      type="datetime-local"
                      className={`form-input ${fieldErrors.departureTime ? 'has-error' : ''}`}
                      value={form.departureTime}
                      onChange={handleFieldChange('departureTime')}
                    />
                    {fieldErrors.departureTime && (
                      <span className="field-error">{fieldErrors.departureTime}</span>
                    )}
                  </div>

                  <div className="form-field">
                    <label htmlFor="admin-arrival" className="form-label">
                      Arrival Time
                    </label>
                    <input
                      id="admin-arrival"
                      type="datetime-local"
                      className={`form-input ${fieldErrors.arrivalTime ? 'has-error' : ''}`}
                      value={form.arrivalTime}
                      onChange={handleFieldChange('arrivalTime')}
                    />
                    {fieldErrors.arrivalTime && (
                      <span className="field-error">{fieldErrors.arrivalTime}</span>
                    )}
                  </div>

                  <div className="form-field">
                    <label htmlFor="admin-seats" className="form-label">
                      Total Seats
                    </label>
                    <input
                      id="admin-seats"
                      type="number"
                      min={1}
                      max={900}
                      className={`form-input ${fieldErrors.totalSeats ? 'has-error' : ''}`}
                      value={form.totalSeats}
                      onChange={handleFieldChange('totalSeats')}
                    />
                    {fieldErrors.totalSeats && (
                      <span className="field-error">{fieldErrors.totalSeats}</span>
                    )}
                  </div>

                  <div className="form-field">
                    <label htmlFor="admin-price" className="form-label">
                      Ticket Price (INR)
                    </label>
                    <input
                      id="admin-price"
                      type="number"
                      step="0.01"
                      min="0.01"
                      className={`form-input ${fieldErrors.price ? 'has-error' : ''}`}
                      placeholder="4500.00"
                      value={form.price}
                      onChange={handleFieldChange('price')}
                    />
                    {fieldErrors.price && (
                      <span className="field-error">{fieldErrors.price}</span>
                    )}
                  </div>

                  {editingFlight && (
                    <div className="form-field">
                      <label htmlFor="admin-status" className="form-label">
                        Status
                      </label>
                      <select
                        id="admin-status"
                        className="form-input"
                        value={form.status}
                        onChange={handleFieldChange('status')}
                      >
                        <option value="SCHEDULED">SCHEDULED</option>
                        <option value="CANCELLED">CANCELLED</option>
                        <option value="COMPLETED">COMPLETED</option>
                      </select>
                    </div>
                  )}
                </div>

                <div className="modal-footer-actions">
                  <button type="button" className="btn btn-outline" onClick={closeModal}>
                    Cancel
                  </button>
                  <button type="submit" className="btn btn-primary" disabled={saving}>
                    {saving
                      ? 'Saving...'
                      : editingFlight
                        ? 'Save Changes'
                        : 'Create Flight'}
                  </button>
                </div>
              </form>
            </div>
          </div>
        )}
      </div>
    </section>
  );
}

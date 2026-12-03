import { Armchair } from 'lucide-react';

const LEFT_COLUMNS = ['A', 'B', 'C'];
const RIGHT_COLUMNS = ['D', 'E', 'F'];
const ALL_COLUMNS = [...LEFT_COLUMNS, ...RIGHT_COLUMNS];

export default function SeatMapSelector({
  seatMap,
  passengers,
  activePassengerIndex,
  onSelectActivePassenger,
  onAssignSeat,
}) {
  if (!seatMap || !seatMap.totalSeats) {
    return null;
  }

  const occupiedSet = new Set((seatMap.occupiedSeats || []).map((s) => s.toUpperCase()));
  const selectedByPassenger = new Map();
  passengers.forEach((p, idx) => {
    if (p.seatNumber) {
      selectedByPassenger.set(p.seatNumber.toUpperCase(), idx);
    }
  });

  const totalRows = Math.ceil(seatMap.totalSeats / ALL_COLUMNS.length);
  const maxDisplayedRows = Math.min(totalRows, 30);

  const handleSeatClick = (seatCode) => {
    if (occupiedSet.has(seatCode)) return;

    const assignedOwner = selectedByPassenger.get(seatCode);
    if (assignedOwner === activePassengerIndex) {
      onAssignSeat(activePassengerIndex, '');
      return;
    }

    if (assignedOwner !== undefined && assignedOwner !== activePassengerIndex) {
      onAssignSeat(assignedOwner, '');
    }
    onAssignSeat(activePassengerIndex, seatCode);

    const nextUnassigned = passengers.findIndex(
      (p, idx) => idx !== activePassengerIndex && !p.seatNumber
    );
    if (nextUnassigned !== -1) {
      onSelectActivePassenger(nextUnassigned);
    }
  };

  const renderSeatButton = (rowNumber, letter, colIdx) => {
    const seatIndex = (rowNumber - 1) * ALL_COLUMNS.length + colIdx;
    if (seatIndex >= seatMap.totalSeats) {
      return <span key={`${rowNumber}${letter}`} className="seat-spacer" />;
    }

    const seatCode = `${rowNumber}${letter}`;
    const isOccupied = occupiedSet.has(seatCode);
    const ownerIdx = selectedByPassenger.get(seatCode);
    const isSelected = ownerIdx !== undefined;
    const isActiveOwner = ownerIdx === activePassengerIndex;

    return (
      <button
        key={seatCode}
        type="button"
        disabled={isOccupied}
        className={`cabin-seat ${isOccupied ? 'occupied' : ''} ${
          isSelected ? (isActiveOwner ? 'selected-active' : 'selected') : ''
        }`}
        aria-label={`Seat ${seatCode}${isOccupied ? ' occupied' : isSelected ? ` assigned to passenger ${ownerIdx + 1}` : ' available'}`}
        onClick={() => handleSeatClick(seatCode)}
      >
        {seatCode}
      </button>
    );
  };

  return (
    <div className="seat-map-card">
      <div className="seat-map-header">
        <div>
          <h2 className="summary-title" style={{ marginBottom: '0.2rem', display: 'flex', alignItems: 'center', gap: '0.45rem' }}>
            <Armchair size={18} color="#0284C7" />
            <span>Select Cabin Seats (Optional)</span>
          </h2>
          <p className="page-subtitle" style={{ fontSize: '0.86rem' }}>
            Click seats on the cabin map for each passenger, or leave blank for automatic assignment.
          </p>
        </div>

        <div className="seat-legend">
          <span className="legend-item">
            <span className="legend-swatch available" /> Available
          </span>
          <span className="legend-item">
            <span className="legend-swatch selected" /> Selected
          </span>
          <span className="legend-item">
            <span className="legend-swatch occupied" /> Occupied
          </span>
        </div>
      </div>

      <div className="passenger-seat-tabs">
        {passengers.map((p, idx) => (
          <button
            key={idx}
            type="button"
            className={`passenger-seat-tab ${activePassengerIndex === idx ? 'active' : ''}`}
            onClick={() => onSelectActivePassenger(idx)}
          >
            <span>{p.fullName.trim() || `Passenger ${idx + 1}`}</span>
            <strong>{p.seatNumber || 'Auto'}</strong>
          </button>
        ))}
      </div>

      <div className="cabin-fuselage">
        <div className="cabin-nose">Cockpit · Front of Aircraft</div>
        <div className="cabin-col-headers">
          <span>A</span>
          <span>B</span>
          <span>C</span>
          <span className="aisle-col">Aisle</span>
          <span>D</span>
          <span>E</span>
          <span>F</span>
        </div>
        <div className="cabin-rows-scroll">
          {Array.from({ length: maxDisplayedRows }, (_, r) => r + 1).map((rowNum) => (
            <div key={rowNum} className="cabin-row">
              {LEFT_COLUMNS.map((col, idx) => renderSeatButton(rowNum, col, idx))}
              <span className="aisle-row-num">{rowNum}</span>
              {RIGHT_COLUMNS.map((col, idx) =>
                renderSeatButton(rowNum, col, LEFT_COLUMNS.length + idx)
              )}
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}

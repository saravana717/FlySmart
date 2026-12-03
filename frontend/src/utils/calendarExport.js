import { formatDateTime } from './formatters';

function toIcsTimestamp(isoString) {
  const date = new Date(isoString);
  if (Number.isNaN(date.getTime())) {
    return '';
  }
  return date.toISOString().replace(/[-:]/g, '').replace(/\.\d{3}Z$/, 'Z');
}

function escapeIcsText(value) {
  return String(value || '')
    .replace(/\\/g, '\\\\')
    .replace(/\n/g, '\\n')
    .replace(/,/g, '\\,')
    .replace(/;/g, '\\;');
}

export function buildWhatsappTicketUrl(booking) {
  const flight = booking?.flight;
  if (!booking || !flight) {
    return 'https://wa.me/';
  }

  const seats = (booking.passengers || [])
    .map((p) => `${p.fullName} [${p.seatNumber || 'TBD'}]`)
    .join(', ');

  const text = booking.status === 'CONFIRMED'
    ? `FlySmart E-Ticket Confirmed! PNR: ${booking.pnr} | Flight: ${flight.flightNumber} (${flight.sourceCode} -> ${flight.destinationCode}) | Dep: ${formatDateTime(flight.departureTime)} | Passengers: ${seats}`
    : `FlySmart Booking Cancelled: PNR ${booking.pnr} (${flight.flightNumber} ${flight.sourceCode} -> ${flight.destinationCode})`;

  return `https://wa.me/?text=${encodeURIComponent(text)}`;
}

export function downloadFlightCalendarEvent(booking) {
  const flight = booking?.flight;
  if (!booking || !flight) return;

  const dtStart = toIcsTimestamp(flight.departureTime);
  const dtEnd = toIcsTimestamp(flight.arrivalTime);
  const dtStamp = toIcsTimestamp(new Date().toISOString());

  const passengers = (booking.passengers || [])
    .map((p) => `${p.fullName} (Seat ${p.seatNumber || 'TBD'})`)
    .join(', ');

  const icsContent = [
    'BEGIN:VCALENDAR',
    'VERSION:2.0',
    'PRODID:-//FlySmart//Airline Reservation System//EN',
    'BEGIN:VEVENT',
    `UID:flysmart-${booking.pnr}@flysmart.app`,
    `DTSTAMP:${dtStamp}`,
    `DTSTART:${dtStart}`,
    `DTEND:${dtEnd}`,
    `SUMMARY:${escapeIcsText(`${flight.airlineName} ${flight.flightNumber}: ${flight.sourceCode} to ${flight.destinationCode} (PNR ${booking.pnr})`)}`,
    `LOCATION:${escapeIcsText(`${flight.sourceCity} (${flight.sourceCode}) -> ${flight.destinationCity} (${flight.destinationCode})`)}`,
    `DESCRIPTION:${escapeIcsText(`PNR: ${booking.pnr}\\nStatus: ${booking.status}\\nPassengers: ${passengers}`)}`,
    'END:VEVENT',
    'END:VCALENDAR',
  ].join('\r\n');

  const blob = new Blob([icsContent], { type: 'text/calendar;charset=utf-8' });
  const url = window.URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.setAttribute('download', `FlySmart-${booking.pnr}.ics`);
  document.body.appendChild(link);
  link.click();
  link.remove();
  window.URL.revokeObjectURL(url);
}

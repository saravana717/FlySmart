import axiosInstance from './axiosInstance';

export async function browseFlights({
  source,
  destination,
  maxPrice,
  page = 0,
  size = 6,
  sortBy = 'departureTime',
  sortDir = 'asc',
} = {}) {
  const { data } = await axiosInstance.get('/flights', {
    params: {
      ...(source ? { source } : {}),
      ...(destination ? { destination } : {}),
      ...(maxPrice ? { maxPrice } : {}),
      page,
      size,
      sortBy,
      sortDir,
    },
  });
  return data;
}

export async function getFlightSummary() {
  const { data } = await axiosInstance.get('/flights/summary');
  return data;
}

export async function searchFlights({
  source,
  destination,
  date,
  passengers = 1,
  page = 0,
  size = 6,
  sortBy = 'departureTime',
  sortDir = 'asc',
}) {
  const { data } = await axiosInstance.get('/flights/search', {
    params: {
      source,
      destination,
      date,
      passengers,
      page,
      size,
      sortBy,
      sortDir,
    },
  });
  return data;
}

export async function getFlightById(flightId) {
  const { data } = await axiosInstance.get(`/flights/${flightId}`);
  return data;
}

export async function getFlightSeatMap(flightId) {
  const { data } = await axiosInstance.get(`/flights/${flightId}/seats`);
  return data;
}

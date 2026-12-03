import axiosInstance from './axiosInstance';

export async function getAdminFlights({
  page = 0,
  size = 10,
  sortBy = 'departureTime',
  sortDir = 'asc',
} = {}) {
  const { data } = await axiosInstance.get('/admin/flights', {
    params: { page, size, sortBy, sortDir },
  });
  return data;
}

export async function createAdminFlight(payload) {
  const { data } = await axiosInstance.post('/admin/flights', payload);
  return data;
}

export async function updateAdminFlight(flightId, payload) {
  const { data } = await axiosInstance.put(`/admin/flights/${flightId}`, payload);
  return data;
}

export async function deleteAdminFlight(flightId) {
  await axiosInstance.delete(`/admin/flights/${flightId}`);
}

export async function getAdminAnalytics() {
  const { data } = await axiosInstance.get('/admin/analytics');
  return data;
}

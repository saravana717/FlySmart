import axiosInstance from './axiosInstance';

export async function createBooking(payload) {
  const { data } = await axiosInstance.post('/bookings', payload);
  return data;
}

export async function getMyBookings() {
  const { data } = await axiosInstance.get('/bookings/my');
  return data;
}

export async function getBookingByPnr(pnr) {
  const { data } = await axiosInstance.get(`/bookings/${encodeURIComponent(pnr)}`);
  return data;
}

export async function cancelBooking(pnr) {
  const { data } = await axiosInstance.patch(`/bookings/${encodeURIComponent(pnr)}/cancel`);
  return data;
}

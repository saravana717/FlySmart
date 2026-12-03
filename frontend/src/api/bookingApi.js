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

export async function getBookingNotifications(pnr) {
  const { data } = await axiosInstance.get(`/bookings/${encodeURIComponent(pnr)}/notifications`);
  return data;
}

export async function resendBookingNotifications(pnr) {
  const { data } = await axiosInstance.post(
    `/bookings/${encodeURIComponent(pnr)}/notifications/resend`
  );
  return data;
}

export async function downloadBoardingPassPdf(pnr) {
  const response = await axiosInstance.get(`/bookings/${encodeURIComponent(pnr)}/ticket.pdf`, {
    responseType: 'blob',
  });
  const blobUrl = window.URL.createObjectURL(new Blob([response.data], { type: 'application/pdf' }));
  const link = document.createElement('a');
  link.href = blobUrl;
  link.setAttribute('download', `FlySmart-Ticket-${pnr}.pdf`);
  document.body.appendChild(link);
  link.click();
  link.remove();
  window.URL.revokeObjectURL(blobUrl);
}

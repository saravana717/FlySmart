import axiosInstance from './axiosInstance';

export async function createFlightWatch({ flightId, watchType, targetPrice, requiredSeats = 1 }) {
  const payload = {
    flightId,
    watchType,
    requiredSeats,
  };
  if (targetPrice !== undefined && targetPrice !== null && targetPrice !== '') {
    payload.targetPrice = Number(targetPrice);
  }
  const { data } = await axiosInstance.post('/watches', payload);
  return data;
}

export async function getMyFlightWatches() {
  const { data } = await axiosInstance.get('/watches/my');
  return data;
}

export async function removeFlightWatch(watchId) {
  await axiosInstance.delete(`/watches/${watchId}`);
}

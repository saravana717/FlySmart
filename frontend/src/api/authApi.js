import axiosInstance from './axiosInstance';

export async function registerUser(payload) {
  const { data } = await axiosInstance.post('/auth/register', payload);
  return data;
}

export async function loginUser(payload) {
  const { data } = await axiosInstance.post('/auth/login', payload);
  return data;
}

export async function fetchCurrentUser() {
  const { data } = await axiosInstance.get('/auth/me');
  return data;
}

const TOKEN_STORAGE_KEY = 'flysmart_access_token';

export const tokenStorage = {
  getToken() {
    try {
      return window.localStorage.getItem(TOKEN_STORAGE_KEY);
    } catch {
      return null;
    }
  },
  setToken(token) {
    try {
      if (token) {
        window.localStorage.setItem(TOKEN_STORAGE_KEY, token);
      }
    } catch {
      // Ignore storage quota or private mode failures gracefully
    }
  },
  clearToken() {
    try {
      window.localStorage.removeItem(TOKEN_STORAGE_KEY);
    } catch {
      // Ignore storage failures gracefully
    }
  },
};

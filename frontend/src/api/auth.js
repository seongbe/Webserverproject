import { request, ensureCsrfCookie } from './client.js';

export async function login(loginId, password) {
  await ensureCsrfCookie();
  return request('/api/auth/login', { method: 'POST', body: { loginId, password } });
}

export function logout() {
  return request('/api/auth/logout', { method: 'POST' });
}

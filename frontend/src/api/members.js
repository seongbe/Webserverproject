import { request, ensureCsrfCookie } from './client.js';

export async function signUp(form) {
  await ensureCsrfCookie();
  return request('/api/members', { method: 'POST', body: form });
}

export function checkLoginIdExists(loginId) {
  return request(`/api/members/exists?loginId=${encodeURIComponent(loginId)}`);
}

export function getMe() {
  return request('/api/members/me');
}

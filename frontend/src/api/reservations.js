import { request } from './client.js';

/** idempotencyKey: 같은 시도를 재전송할 때 같은 값을 써야 중복 예매가 생기지 않는다 */
export function reserve(matchId, seatIds, idempotencyKey) {
  return request('/api/reservations', {
    method: 'POST',
    body: { matchId, seatIds },
    headers: { 'Idempotency-Key': idempotencyKey },
  });
}

export const getMyReservations = () => request('/api/reservations/me');
export const getReservation = (id) => request(`/api/reservations/${id}`);
export const cancelReservation = (id) => request(`/api/reservations/${id}/cancel`, { method: 'POST' });

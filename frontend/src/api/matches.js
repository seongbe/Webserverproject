import { request } from './client.js';

export const getMatches = () => request('/api/matches');
export const getMatch = (matchId) => request(`/api/matches/${matchId}`);
export const getSeats = (matchId) => request(`/api/matches/${matchId}/seats`);

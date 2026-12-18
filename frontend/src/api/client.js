/** 백엔드 ErrorResponse(code, message)를 담는 에러 */
export class ApiError extends Error {
  constructor(status, code, message) {
    super(message);
    this.status = status;
    this.code = code;
  }
}

function readCookie(name) {
  const match = document.cookie.match(new RegExp('(?:^|; )' + name + '=([^;]*)'));
  return match ? decodeURIComponent(match[1]) : null;
}

const UNSAFE_METHODS = ['POST', 'PUT', 'PATCH', 'DELETE'];

/**
 * 공통 요청 함수.
 * - 세션 쿠키를 같이 보낸다 (vite proxy로 같은 출처)
 * - 상태를 바꾸는 요청은 XSRF-TOKEN 쿠키 값을 X-XSRF-TOKEN 헤더로 보낸다 (설계 1.5)
 */
export async function request(path, { method = 'GET', body, headers = {} } = {}) {
  const finalHeaders = { Accept: 'application/json', ...headers };
  if (body !== undefined) finalHeaders['Content-Type'] = 'application/json';
  if (UNSAFE_METHODS.includes(method)) {
    const token = readCookie('XSRF-TOKEN');
    if (token) finalHeaders['X-XSRF-TOKEN'] = token;
  }

  let res;
  try {
    res = await fetch(path, {
      method,
      headers: finalHeaders,
      body: body !== undefined ? JSON.stringify(body) : undefined,
      credentials: 'same-origin',
    });
  } catch {
    throw new ApiError(0, 'NETWORK_ERROR', '서버에 연결할 수 없습니다.');
  }

  if (res.status === 204) return null;
  const data = await res.json().catch(() => null);
  if (!res.ok) {
    throw new ApiError(res.status, data?.code ?? 'UNKNOWN', data?.message ?? '요청을 처리하지 못했습니다.');
  }
  return data;
}

/** 첫 상태 변경 요청 전에 XSRF-TOKEN 쿠키가 없으면 GET 한 번으로 발급받는다 */
export async function ensureCsrfCookie() {
  if (readCookie('XSRF-TOKEN')) return;
  await fetch('/api/matches', { credentials: 'same-origin' }).catch(() => {});
}

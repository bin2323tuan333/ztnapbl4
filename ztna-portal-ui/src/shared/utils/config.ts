/**
 * Địa chỉ API của ZTNA Server. Mặc định là https://<máy đang mở trang>:443,
 * đặt VITE_API_URL (vd http://192.168.1.10:443 khi server tắt TLS) để đổi.
 */
export const BACKEND_URL: string =
    (import.meta.env.VITE_API_URL as string | undefined)?.replace(/\/+$/, '') ||
    `https://${window.location.hostname}:443`;

/** Địa chỉ Agent chạy trên máy người dùng. */
export const AGENT_URL: string =
    (import.meta.env.VITE_AGENT_URL as string | undefined)?.replace(/\/+$/, '') ||
    'http://127.0.0.1:9999';

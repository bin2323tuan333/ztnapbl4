import { BACKEND_URL } from './config';

export class ApiError extends Error {
    status: number;
    code?: string;
    data?: any;

    constructor(message: string, status: number, code?: string, data?: any) {
        super(message);
        this.status = status;
        this.code = code;
        this.data = data;
    }
}

const NETWORK_ERROR_MESSAGE =
    `Không kết nối được ZTNA Server (${BACKEND_URL}). Nếu server dùng chứng chỉ tự ký, ` +
    `hãy mở ${BACKEND_URL} trong trình duyệt một lần và chấp nhận chứng chỉ, rồi tải lại trang.`;

const doFetch = async (url: string, options: RequestInit): Promise<Response> => {
    try {
        return await fetch(url, options);
    } catch {
        throw new ApiError(NETWORK_ERROR_MESSAGE, 0, 'NETWORK');
    }
};

// Nhiều API cùng nhận 401 khi access token hết hạn thì chỉ gọi /refresh một lần.
let refreshPromise: Promise<string> | null = null;

const refreshAccessToken = (): Promise<string> => {
    if (!refreshPromise) {
        refreshPromise = doFetch(`${BACKEND_URL}/api/v1/auth/refresh`, {
            method: 'POST',
            credentials: 'include',
        })
            .then(async (res) => {
                if (!res.ok) throw new Error('Refresh token hết hạn');
                const body = await res.json();
                const token = body?.data?.accessToken;
                if (!token) throw new Error('Phản hồi refresh không có access token');
                localStorage.setItem('accessToken', token);
                return token as string;
            })
            .finally(() => {
                refreshPromise = null;
            });
    }
    return refreshPromise;
};

const NO_REFRESH_PATHS = ['/api/v1/auth/login', '/api/v1/auth/refresh', '/api/v1/auth/logout'];

const request = async (path: string, method: string, body?: any, retried = false): Promise<any> => {
    const token = localStorage.getItem('accessToken');
    const headers: Record<string, string> = { 'Content-Type': 'application/json' };
    if (token) headers['Authorization'] = `Bearer ${token}`;

    const options: RequestInit = { method, headers, credentials: 'include' };
    if (body !== undefined && method !== 'GET') options.body = JSON.stringify(body);

    const res = await doFetch(`${BACKEND_URL}${path}`, options);

    if (res.status === 401 && !retried && !NO_REFRESH_PATHS.includes(path)) {
        try {
            await refreshAccessToken();
        } catch {
            localStorage.removeItem('accessToken');
            window.location.href = '/login';
            throw new ApiError('Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.', 401, 'AUTH_004');
        }
        return request(path, method, body, true);
    }

    const text = await res.text();
    let data: any = null;
    if (text) {
        try {
            data = JSON.parse(text);
        } catch {
            data = { message: text };
        }
    }

    if (!res.ok) {
        throw new ApiError(data?.message || data?.error || `Lỗi HTTP: ${res.status}`, res.status, data?.code, data);
    }

    return data && data.data !== undefined ? data.data : data;
};

export const getRequest = (path: string) => request(path, 'GET');
export const patchRequest = (path: string, body?: any) => request(path, 'PATCH', body);
export const postRequest = (path: string, body?: any) => request(path, 'POST', body);
export const putRequest = (path: string, body: any) => request(path, 'PUT', body);
export const deleteRequest = (path: string) => request(path, 'DELETE');

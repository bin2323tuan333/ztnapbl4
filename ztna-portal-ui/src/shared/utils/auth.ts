import { jwtDecode } from 'jwt-decode';
import { BACKEND_URL } from './config';

export interface JwtPayload {
    sub: string;
    role: string;
    exp: number;
}

export function getCurrentUser(): JwtPayload | null {
    const token = localStorage.getItem('accessToken');
    if (!token) return null;
    try {
        return jwtDecode<JwtPayload>(token);
    } catch {
        return null;
    }
}

export function clearSession(): void {
    localStorage.removeItem('accessToken');
    localStorage.removeItem('username');
    localStorage.removeItem('role');
}

/**
 * Đăng xuất: gọi server thu hồi refresh token (cookie httpOnly) rồi xoá dữ liệu phía trình duyệt.
 * Server lỗi hoặc mất mạng vẫn xoá dữ liệu local để người dùng thoát được.
 */
export async function logout(): Promise<void> {
    try {
        await fetch(`${BACKEND_URL}/api/v1/auth/logout`, { method: 'POST', credentials: 'include' });
    } catch {
        /* vẫn xoá phía trình duyệt */
    }
    clearSession();
}

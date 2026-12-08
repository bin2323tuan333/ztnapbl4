/**
 * Lấy thông báo lỗi để hiện trên giao diện. Server đã trả thông báo tiếng Việt kèm mã lỗi,
 * nên ưu tiên dùng nguyên văn; chỉ khi không có mới dựa vào mã HTTP.
 */
export function getErrorMessage(err: any, fallback: string = 'Có lỗi xảy ra, vui lòng thử lại'): { message: string; code?: string } {
    if (err?.message) {
        return { message: err.message, code: err.code };
    }
    switch (err?.status) {
        case 400: return { message: 'Yêu cầu không hợp lệ', code: err.code };
        case 401: return { message: 'Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại', code: err.code };
        case 403: return { message: 'Bạn không có quyền thực hiện thao tác này', code: err.code };
        case 404: return { message: 'Không tìm thấy tài nguyên', code: err.code };
        case 409: return { message: 'Dữ liệu đã tồn tại hoặc xung đột', code: err.code };
        case 429: return { message: 'Thao tác quá nhiều lần, hãy thử lại sau', code: err.code };
        case 500: return { message: 'Lỗi hệ thống, vui lòng liên hệ quản trị viên', code: err.code };
        default: return { message: fallback, code: err?.code };
    }
}

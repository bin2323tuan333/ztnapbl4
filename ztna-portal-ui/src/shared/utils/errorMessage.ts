// Ánh xạ mã lỗi từ backend → thông báo bạn muốn hiện trên giao diện
export const ERROR_MESSAGES: Record<string, string> = {
    // Auth
    AUTH_001: "Sai tên đăng nhập hoặc mật khẩu",
    AUTH_002: "Bạn cần đăng nhập để tiếp tục",
    AUTH_004: "Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại",
    AUTH_010: "Tài khoản của bạn đã bị khóa",
    AUTH_011: "Bạn không có quyền thực hiện thao tác này",

    // Validation
    VAL_001: "Dữ liệu đầu vào không hợp lệ, vui lòng kiểm tra lại",
    VAL_002: "Yêu cầu không hợp lệ",

    // User
    USR_001: "Không tìm thấy tài khoản",
    USR_002: "Tên đăng nhập đã tồn tại, vui lòng chọn tên khác",
    USR_003: "Email đã được sử dụng bởi tài khoản khác",
    USR_004: "Không thể thao tác với chính mình",
    USR_005: "Tài khoản đang được sử dụng, vui lòng khóa thay vì xóa",
    USR_006: "Mật khẩu hiện tại không chính xác",
    USR_007: "Mật khẩu xác nhận không khớp",
    USR_008: "Mật khẩu mới phải khác mật khẩu hiện tại",

    // Connector
    CON_001: "Tên Connector đã tồn tại, vui lòng chọn tên khác",
    CON_002: "Không tìm thấy Connector",
    CON_003: "Connector đang có ứng dụng, hãy xóa hoặc chuyển ứng dụng trước",

    // App / Resource
    APP_001: "Tên ứng dụng đã tồn tại",
    APP_002: "Ứng dụng đang được sử dụng, vui lòng tắt thay vì xóa",

    // Rule
    RULE_101: "Tên Rule đã tồn tại",
    RULE_102: "Không tìm thấy Rule",
    RULE_103: "Thời điểm hết hạn phải ở trong tương lai",

    // System
    SYS_001: "Có lỗi xảy ra từ hệ thống, vui lòng thử lại sau",
    SYS_002: "Đường dẫn API không tồn tại",
    SYS_003: "Phương thức HTTP không được hỗ trợ",
};

export function getErrorMessage(err: any, fallback: string = "Có lỗi xảy ra, vui lòng thử lại"): { message: string; code?: string } {
    // Ưu tiên thông báo từ backend nếu có mã lỗi
    if (err?.code && ERROR_MESSAGES[err.code]) {
        return { message: ERROR_MESSAGES[err.code], code: err.code };
    }
    // Lấy message từ backend trả về
    if (err?.message) {
        return { message: err.message, code: err.code };
    }
    // Dựa trên status HTTP nếu không có message
    switch (err?.status) {
        case 400: return { message: "Yêu cầu không hợp lệ", code: err.code };
        case 401: return { message: "Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại", code: err.code };
        case 403: return { message: "Bạn không có quyền thực hiện thao tác này", code: err.code };
        case 404: return { message: "Không tìm thấy tài nguyên", code: err.code };
        case 409: return { message: "Dữ liệu đã tồn tại hoặc xung đột", code: err.code };
        case 500: return { message: "Lỗi hệ thống, vui lòng liên hệ quản trị viên", code: err.code };
        default: return { message: fallback, code: err.code };
    }
}

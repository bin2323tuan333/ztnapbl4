import type { RuleContext } from '../api/ruleApi';

/** "08:00:00" → "08:00" để hiển thị và đưa vào ô input type="time". */
export const shortTime = (t: string | null | undefined): string => (t ? t.slice(0, 5) : '');

/** Mô tả ngắn điều kiện ngữ cảnh của rule, vd "08:00–17:30 · 192.168.1.0/24". */
export const describeContext = (ctx: RuleContext): string => {
    const parts: string[] = [];
    if (ctx.allowedFrom && ctx.allowedTo) {
        parts.push(`${shortTime(ctx.allowedFrom)}–${shortTime(ctx.allowedTo)}`);
    }
    if (ctx.allowedCidrs) parts.push(ctx.allowedCidrs.split(',').map(s => s.trim()).join(', '));
    return parts.join(' · ');
};

/** Kiểm tra phía giao diện trước khi gửi; server vẫn kiểm lại. Trả về thông báo lỗi hoặc null. */
export const validateContext = (from: string, to: string, cidrs: string): string | null => {
    if ((from && !to) || (!from && to)) return 'Khung giờ phải có cả giờ bắt đầu và giờ kết thúc';
    if (from && to && from === to) return 'Giờ bắt đầu và giờ kết thúc phải khác nhau';
    if (cidrs.length > 500) return 'Danh sách dải IP không được vượt quá 500 ký tự';
    return null;
};

export const toContextPayload = (from: string, to: string, cidrs: string): RuleContext => ({
    allowedFrom: from || null,
    allowedTo: to || null,
    allowedCidrs: cidrs.trim() || null,
});

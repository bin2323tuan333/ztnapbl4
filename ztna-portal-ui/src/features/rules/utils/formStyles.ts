import type { CSSProperties } from 'react';

export const toLocalDateTimeInput = (d: Date): string => {
    const pad = (n: number) => String(n).padStart(2, '0');
    return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
};

/** Tính mốc hết hạn từ một lựa chọn nhanh; trả '' cho "Vô thời hạn". */
export const quickExpires = (value: string): string => {
    if (value === 'unlimited') return '';
    const base = new Date();
    switch (value) {
        case '7d': base.setDate(base.getDate() + 7); break;
        case '1m': base.setMonth(base.getMonth() + 1); break;
        case '3m': base.setMonth(base.getMonth() + 3); break;
        case '6m': base.setMonth(base.getMonth() + 6); break;
        case '1y': base.setFullYear(base.getFullYear() + 1); break;
    }
    return toLocalDateTimeInput(base);
};

export const labelStyle: CSSProperties = {
    display: 'flex',
    alignItems: 'center',
    gap: '6px',
    fontSize: '13px',
    fontWeight: 500,
    marginBottom: '6px',
    color: '#334155'
};

export const inputStyle: CSSProperties = {
    width: '100%',
    height: '42px',
    padding: '0 12px',
    border: '1px solid #e2e8f0',
    borderRadius: '8px',
    fontSize: '14px',
    outline: 'none',
    boxSizing: 'border-box',
    fontFamily: 'inherit',
    background: '#fff'
};

export const sectionBoxStyle: CSSProperties = {
    marginBottom: '16px',
    padding: '16px',
    background: '#fff',
    border: '1px solid #e2e8f0',
    borderRadius: '8px',
};

export const quickOptions = [
    { label: 'Vô thời hạn', value: 'unlimited' },
    { label: '7 ngày', value: '7d' },
    { label: '1 tháng', value: '1m' },
    { label: '3 tháng', value: '3m' },
    { label: '6 tháng', value: '6m' },
    { label: '1 năm', value: '1y' },
];

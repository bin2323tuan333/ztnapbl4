import type { CSSProperties } from 'react';
import { Clock3, Network } from 'lucide-react';

interface Props {
    from: string;
    to: string;
    cidrs: string;
    onFromChange: (v: string) => void;
    onToChange: (v: string) => void;
    onCidrsChange: (v: string) => void;
    disabled?: boolean;
    labelStyle: CSSProperties;
    inputStyle: CSSProperties;
}

/** Điều kiện ngữ cảnh của rule: chỉ cho truy cập trong khung giờ và từ dải IP nhất định. */
export const RuleContextFields = ({
    from, to, cidrs, onFromChange, onToChange, onCidrsChange, disabled, labelStyle, inputStyle,
}: Props) => (
    <>
        <div style={{ marginBottom: '16px' }}>
            <label style={labelStyle}><Clock3 size={16} /> Khung giờ được truy cập</label>
            <div className="rule-time-row">
                <input type="time" value={from} onChange={e => onFromChange(e.target.value)} disabled={disabled} style={inputStyle} aria-label="Từ giờ" />
                <span style={{ color: '#64748b' }}>đến</span>
                <input type="time" value={to} onChange={e => onToChange(e.target.value)} disabled={disabled} style={inputStyle} aria-label="Đến giờ" />
                {(from || to) && (
                    <button type="button" className="btn-outline rule-clear-btn" onClick={() => { onFromChange(''); onToChange(''); }} disabled={disabled}>
                        Bỏ
                    </button>
                )}
            </div>
            <div style={{ fontSize: 12, color: '#94a3b8', marginTop: 6 }}>
                Để trống: mọi lúc. Giờ bắt đầu lớn hơn giờ kết thúc nghĩa là qua đêm (vd 22:00 đến 06:00).
            </div>
        </div>

        <div style={{ marginBottom: '16px' }}>
            <label style={labelStyle}><Network size={16} /> Dải IP được truy cập</label>
            <input
                type="text"
                value={cidrs}
                onChange={e => onCidrsChange(e.target.value)}
                disabled={disabled}
                style={inputStyle}
                placeholder="VD: 192.168.1.0/24, 10.0.0.5"
                maxLength={500}
            />
            <div style={{ fontSize: 12, color: '#94a3b8', marginTop: 6 }}>
                Để trống: mọi địa chỉ. Ngăn cách bằng dấu phẩy, hỗ trợ IPv4/IPv6 và CIDR.
            </div>
        </div>
    </>
);

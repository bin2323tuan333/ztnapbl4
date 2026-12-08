import { useEffect, useState, type FormEvent } from 'react';
import { X, Pencil, AlertCircle, Clock } from 'lucide-react';
import { ruleApi, type RuleDetail } from '../api/ruleApi';
import { getErrorMessage } from '@/shared/utils/errorMessage';
import { inputStyle, labelStyle, quickExpires, quickOptions, toLocalDateTimeInput } from '../utils/formStyles';
import { shortTime, toContextPayload, validateContext } from '../utils/ruleContext';
import { RuleContextFields } from './RuleContextFields';

interface Props {
    rule: RuleDetail | null;
    onClose: () => void;
    onSaved: () => void;
}

const NAME_MAX = 100;
const DESC_MAX = 255;

/** Sửa tên, mô tả, thời hạn và điều kiện ngữ cảnh của rule. */
export const EditRuleModal = ({ rule, onClose, onSaved }: Props) => {
    const [name, setName] = useState('');
    const [description, setDescription] = useState('');
    const [expiresAt, setExpiresAt] = useState('');
    const [allowedFrom, setAllowedFrom] = useState('');
    const [allowedTo, setAllowedTo] = useState('');
    const [allowedCidrs, setAllowedCidrs] = useState('');
    const [isSubmitting, setIsSubmitting] = useState(false);
    const [error, setError] = useState('');

    const originalExpires = rule?.expiresAt ? toLocalDateTimeInput(new Date(rule.expiresAt)) : '';

    useEffect(() => {
        if (!rule) return;
        setName(rule.name);
        setDescription(rule.description || '');
        setExpiresAt(rule.expiresAt ? toLocalDateTimeInput(new Date(rule.expiresAt)) : '');
        setAllowedFrom(shortTime(rule.allowedFrom));
        setAllowedTo(shortTime(rule.allowedTo));
        setAllowedCidrs(rule.allowedCidrs || '');
        setError('');
    }, [rule]);

    if (!rule) return null;

    const handleClose = () => {
        if (!isSubmitting) onClose();
    };

    const handleSubmit = async (e: FormEvent) => {
        e.preventDefault();
        const trimmedName = name.trim();
        const trimmedDesc = description.trim();
        if (!trimmedName) { setError('Vui lòng nhập tên Rule'); return; }
        if (trimmedDesc.length > DESC_MAX) { setError(`Mô tả không được vượt quá ${DESC_MAX} ký tự`); return; }

        const contextError = validateContext(allowedFrom, allowedTo, allowedCidrs);
        if (contextError) { setError(contextError); return; }

        // Không đổi thời hạn thì gửi lại đúng giá trị cũ để server không bắt lỗi "hết hạn phải ở tương lai"
        let expiresIso: string | null = null;
        if (expiresAt === originalExpires) {
            expiresIso = rule.expiresAt;
        } else if (expiresAt) {
            const until = new Date(expiresAt);
            if (isNaN(until.getTime())) { setError('Ngày hết hạn không hợp lệ'); return; }
            if (until.getTime() <= Date.now()) { setError('Ngày hết hạn phải ở trong tương lai'); return; }
            expiresIso = until.toISOString();
        }

        setIsSubmitting(true);
        setError('');
        try {
            await ruleApi.updateRule(rule.id, {
                name: trimmedName,
                description: trimmedDesc || null,
                expiresAt: expiresIso,
                ...toContextPayload(allowedFrom, allowedTo, allowedCidrs),
            });
            onSaved();
            onClose();
        } catch (err: any) {
            setError(getErrorMessage(err, 'Lưu Rule thất bại').message);
        } finally {
            setIsSubmitting(false);
        }
    };

    return (
        <div className="modal-overlay" style={{ zIndex: 1100 }} onClick={handleClose}>
            <div className="form-modal-content" style={{ maxWidth: '560px', maxHeight: '90vh', overflowY: 'auto' }} onClick={e => e.stopPropagation()}>
                <div className="modal-header">
                    <div style={{ display: 'flex', alignItems: 'center', gap: '12px' }}>
                        <div className="modal-title-icon" style={{ background: '#eff6ff', color: '#3b82f6' }}>
                            <Pencil size={20} />
                        </div>
                        <h2>Sửa Rule</h2>
                    </div>
                    <button className="modal-close-btn" onClick={handleClose}><X size={20} /></button>
                </div>

                <form onSubmit={handleSubmit} style={{ padding: '24px' }}>
                    <div style={{ marginBottom: '16px' }}>
                        <label style={{ ...labelStyle, justifyContent: 'space-between' }}>
                            <span>Tên Rule <span style={{ color: '#ef4444' }}>*</span></span>
                            <span style={{ fontWeight: 400, color: '#94a3b8' }}>{name.length}/{NAME_MAX}</span>
                        </label>
                        <input type="text" style={inputStyle} value={name} onChange={e => setName(e.target.value)}
                            disabled={isSubmitting} maxLength={NAME_MAX} autoFocus />
                    </div>

                    <div style={{ marginBottom: '16px' }}>
                        <label style={{ ...labelStyle, justifyContent: 'space-between' }}>
                            <span>Mô tả</span>
                            <span style={{ fontWeight: 400, color: '#94a3b8' }}>{description.length}/{DESC_MAX}</span>
                        </label>
                        <textarea rows={3} style={{ ...inputStyle, height: 'auto', padding: '10px 12px', resize: 'vertical' }}
                            value={description} onChange={e => setDescription(e.target.value)} disabled={isSubmitting} maxLength={DESC_MAX} />
                    </div>

                    <div style={{ marginBottom: '16px' }}>
                        <label style={labelStyle}><Clock size={16} /> Hạn sử dụng</label>
                        <input type="datetime-local" value={expiresAt} onChange={e => setExpiresAt(e.target.value)}
                            disabled={isSubmitting} style={inputStyle} />
                        <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap', marginTop: '10px' }}>
                            {quickOptions.map(opt => {
                                const active = opt.value === 'unlimited' && !expiresAt;
                                return (
                                    <button key={opt.value} type="button" onClick={() => setExpiresAt(quickExpires(opt.value))}
                                        disabled={isSubmitting}
                                        style={{
                                            fontSize: '12px', padding: '6px 12px', borderRadius: '6px',
                                            border: `1px solid ${active ? '#0f172a' : '#e2e8f0'}`,
                                            background: active ? '#0f172a' : '#fff',
                                            color: active ? '#fff' : '#475569',
                                            cursor: isSubmitting ? 'not-allowed' : 'pointer', fontWeight: 500,
                                        }}>
                                        {opt.label}
                                    </button>
                                );
                            })}
                        </div>
                    </div>

                    <RuleContextFields
                        from={allowedFrom}
                        to={allowedTo}
                        cidrs={allowedCidrs}
                        onFromChange={setAllowedFrom}
                        onToChange={setAllowedTo}
                        onCidrsChange={setAllowedCidrs}
                        disabled={isSubmitting}
                        labelStyle={labelStyle}
                        inputStyle={inputStyle}
                    />

                    {error && (
                        <div style={{ display: 'flex', alignItems: 'center', gap: '8px', padding: '12px', background: '#fef2f2', color: '#b91c1c', borderRadius: '8px', fontSize: '13px', marginBottom: '16px' }}>
                            <AlertCircle size={16} /> {error}
                        </div>
                    )}

                    <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '12px', marginTop: '8px' }}>
                        <button type="button" onClick={handleClose} disabled={isSubmitting}
                            style={{ padding: '10px 20px', border: '1px solid #e2e8f0', background: '#fff', borderRadius: '8px', cursor: 'pointer', fontWeight: 500 }}>
                            Hủy
                        </button>
                        <button type="submit" disabled={isSubmitting}
                            style={{ padding: '10px 20px', background: '#0f172a', color: '#fff', border: 'none', borderRadius: '8px', cursor: 'pointer', fontWeight: 500 }}>
                            {isSubmitting ? 'Đang lưu...' : 'Lưu'}
                        </button>
                    </div>
                </form>
            </div>
        </div>
    );
};

import { useState, type FormEvent } from 'react';
import Modal from '@/components/common/Modal';
import { patchRequest } from '@/shared/utils/apiClient';
import { getErrorMessage } from '@/shared/utils/errorMessage';
import '@/shared/styles/AdminPage.css';

interface Props {
    isOpen: boolean;
    onClose: () => void;
}

const MIN_LENGTH = 6;

/** Người dùng tự đổi mật khẩu của mình (cần nhập mật khẩu hiện tại). */
export const ChangePasswordModal = ({ isOpen, onClose }: Props) => {
    const [currentPassword, setCurrentPassword] = useState('');
    const [newPassword, setNewPassword] = useState('');
    const [confirm, setConfirm] = useState('');
    const [error, setError] = useState('');
    const [done, setDone] = useState(false);
    const [isSubmitting, setIsSubmitting] = useState(false);

    const reset = () => {
        setCurrentPassword('');
        setNewPassword('');
        setConfirm('');
        setError('');
        setDone(false);
    };

    const handleClose = () => {
        if (isSubmitting) return;
        reset();
        onClose();
    };

    const handleSubmit = async (e: FormEvent) => {
        e.preventDefault();
        if (!currentPassword) { setError('Nhập mật khẩu hiện tại'); return; }
        if (newPassword.length < MIN_LENGTH) { setError(`Mật khẩu mới phải có ít nhất ${MIN_LENGTH} ký tự`); return; }
        if (newPassword !== confirm) { setError('Hai lần nhập mật khẩu mới không khớp'); return; }
        if (newPassword === currentPassword) { setError('Mật khẩu mới phải khác mật khẩu hiện tại'); return; }

        setIsSubmitting(true);
        setError('');
        try {
            await patchRequest('/api/v1/users/me/password', { currentPassword, newPassword });
            setDone(true);
            setCurrentPassword('');
            setNewPassword('');
            setConfirm('');
        } catch (err) {
            setError(getErrorMessage(err, 'Đổi mật khẩu thất bại').message);
        } finally {
            setIsSubmitting(false);
        }
    };

    return (
        <Modal isOpen={isOpen} onClose={handleClose} title="Đổi mật khẩu">
            {done ? (
                <div className="ap-form">
                    <p style={{ margin: 0, color: '#166534' }}>Đã đổi mật khẩu. Lần đăng nhập sau dùng mật khẩu mới.</p>
                    <button className="ap-btn" onClick={handleClose}>Đóng</button>
                </div>
            ) : (
                <form className="ap-form" onSubmit={handleSubmit}>
                    <label className="ap-label">
                        Mật khẩu hiện tại
                        <input className="ap-input" type="password" autoComplete="current-password" value={currentPassword}
                            onChange={e => setCurrentPassword(e.target.value)} disabled={isSubmitting} autoFocus />
                    </label>
                    <label className="ap-label">
                        Mật khẩu mới (tối thiểu {MIN_LENGTH} ký tự)
                        <input className="ap-input" type="password" autoComplete="new-password" value={newPassword}
                            onChange={e => setNewPassword(e.target.value)} disabled={isSubmitting} maxLength={100} />
                    </label>
                    <label className="ap-label">
                        Nhập lại mật khẩu mới
                        <input className="ap-input" type="password" autoComplete="new-password" value={confirm}
                            onChange={e => setConfirm(e.target.value)} disabled={isSubmitting} maxLength={100} />
                    </label>
                    {error && <div className="ap-error" style={{ margin: 0 }}>{error}</div>}
                    <button className="ap-btn" type="submit" disabled={isSubmitting}>
                        {isSubmitting ? 'Đang lưu...' : 'Đổi mật khẩu'}
                    </button>
                </form>
            )}
        </Modal>
    );
};

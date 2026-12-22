import React, { useState } from 'react';
import Modal from '../../../components/common/Modal';
import { patchRequest } from '../../../shared/utils/apiClient';
import './ChangePasswordModal.css';

interface Props {
    isOpen: boolean;
    onClose: () => void;
}

const ChangePasswordModal: React.FC<Props> = ({ isOpen, onClose }) => {
    const [currentPassword, setCurrentPassword] = useState('');
    const [newPassword, setNewPassword] = useState('');
    const [confirmPassword, setConfirmPassword] = useState('');
    const [error, setError] = useState('');
    const [success, setSuccess] = useState('');
    const [loading, setLoading] = useState(false);

    const handleClose = () => {
        setCurrentPassword('');
        setNewPassword('');
        setConfirmPassword('');
        setError('');
        setSuccess('');
        onClose();
    };

    const handleSubmit = async (e: React.FormEvent) => {
        e.preventDefault();
        setError('');
        setSuccess('');

        if (newPassword.length < 6) {
            setError('Mật khẩu mới tối thiểu 6 ký tự');
            return;
        }
        if (newPassword !== confirmPassword) {
            setError('Mật khẩu nhập lại không khớp');
            return;
        }

        setLoading(true);
        try {
            await patchRequest('/api/v1/users/me/password', { currentPassword, newPassword });
            setSuccess('Đổi mật khẩu thành công');
            setCurrentPassword('');
            setNewPassword('');
            setConfirmPassword('');
        } catch (err: any) {
            setError(err?.message || 'Đổi mật khẩu thất bại');
        } finally {
            setLoading(false);
        }
    };

    return (
        <Modal isOpen={isOpen} onClose={handleClose} title="Đổi mật khẩu">
            <form className="cp-form" onSubmit={handleSubmit}>
                <label className="cp-label">Mật khẩu hiện tại</label>
                <input className="cp-input" type="password" value={currentPassword}
                       onChange={(e) => setCurrentPassword(e.target.value)} required />

                <label className="cp-label">Mật khẩu mới</label>
                <input className="cp-input" type="password" value={newPassword}
                       onChange={(e) => setNewPassword(e.target.value)} required />

                <label className="cp-label">Nhập lại mật khẩu mới</label>
                <input className="cp-input" type="password" value={confirmPassword}
                       onChange={(e) => setConfirmPassword(e.target.value)} required />

                {error && <p className="cp-error">{error}</p>}
                {success && <p className="cp-success">{success}</p>}

                <div className="cp-actions">
                    <button type="button" className="cp-btn cp-btn-cancel" onClick={handleClose}>Đóng</button>
                    <button type="submit" className="cp-btn cp-btn-save" disabled={loading}>
                        {loading ? 'Đang lưu...' : 'Lưu'}
                    </button>
                </div>
            </form>
        </Modal>
    );
};

export default ChangePasswordModal;

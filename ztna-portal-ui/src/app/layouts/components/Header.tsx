import React, { useState, useRef, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { Shield, ChevronDown, LogOut, KeyRound, X } from 'lucide-react';
import { logout } from '../../../shared/utils/auth';
import { patchRequest } from '@/shared/utils/apiClient';
import { getErrorMessage } from '@/shared/utils/errorMessage';
import './Header.css';

const Header: React.FC = () => {
    const navigate = useNavigate();
    const [dropdownOpen, setDropdownOpen] = useState(false);
    const [pwModalOpen, setPwModalOpen] = useState(false);

    const [currentPassword, setCurrentPassword] = useState('');
    const [newPassword, setNewPassword] = useState('');
    const [confirmPassword, setConfirmPassword] = useState('');
    const [error, setError] = useState('');
    const [success, setSuccess] = useState('');
    const [loading, setLoading] = useState(false);

    const dropdownRef = useRef<HTMLDivElement>(null);
    const username = localStorage.getItem('username') || 'Admin';

    useEffect(() => {
        const handleClickOutside = (e: MouseEvent) => {
            if (dropdownRef.current && !dropdownRef.current.contains(e.target as Node)) {
                setDropdownOpen(false);
            }
        };
        document.addEventListener('mousedown', handleClickOutside);
        return () => document.removeEventListener('mousedown', handleClickOutside);
    }, []);

    const handleLogout = async () => {
        setDropdownOpen(false);
        await logout(); // thu hồi refresh token phía server
        navigate('/login');
    };

    const handleOpenChangePassword = () => {
        setDropdownOpen(false);
        setCurrentPassword('');
        setNewPassword('');
        setConfirmPassword('');
        setError('');
        setSuccess('');
        setPwModalOpen(true);
    };

    const handleSubmitPassword = async (e: React.FormEvent) => {
        e.preventDefault();
        setError('');
        setSuccess('');

        if (newPassword !== confirmPassword) {
            setError('Mật khẩu xác nhận không khớp.');
            return;
        }

        try {
            setLoading(true);
            await patchRequest('/api/v1/users/me/password', {
                currentPassword,
                newPassword,
                confirmPassword,
            });

            setSuccess('Đổi mật khẩu thành công!');
            setTimeout(() => {
                setPwModalOpen(false);
            }, 1000);
        } catch (err) {
            setError(getErrorMessage(err, 'Đổi mật khẩu thất bại.').message);
        } finally {
            setLoading(false);
        }
    };

    return (
        <>
            <header className="hd-header">
                <div className="hd-left">
                    <div className="hd-logo-icon">
                        <Shield size={24} />
                    </div>
                    <span className="hd-title">ZTNA System</span>
                </div>
                <div className="hd-right" ref={dropdownRef}>
                    <div className="hd-user" onClick={() => setDropdownOpen(!dropdownOpen)}>
                        <div className="hd-avatar">
                            {username.charAt(0).toUpperCase()}
                        </div>
                        <span className="hd-username">{username}</span>
                        <ChevronDown
                            size={16}
                            className={`hd-chevron ${dropdownOpen ? 'hd-chevron-open' : ''}`}
                        />
                    </div>
                    {dropdownOpen && (
                        <div className="hd-dropdown">
                            <button className="hd-dropdown-item" onClick={handleOpenChangePassword}>
                                <KeyRound size={16} />
                                <span>Đổi mật khẩu</span>
                            </button>
                            <button className="hd-dropdown-item" onClick={handleLogout}>
                                <LogOut size={16} />
                                <span>Đăng xuất</span>
                            </button>
                        </div>
                    )}
                </div>
            </header>

            {pwModalOpen && (
                <div className="hd-modal-overlay" onClick={() => setPwModalOpen(false)}>
                    <div className="hd-modal" onClick={(e) => e.stopPropagation()}>
                        <div className="hd-modal-header">
                            <h3>Đổi mật khẩu</h3>
                            <button
                                className="hd-modal-close"
                                onClick={() => setPwModalOpen(false)}
                                aria-label="Đóng"
                            >
                                <X size={18} />
                            </button>
                        </div>

                        <form className="hd-modal-form" onSubmit={handleSubmitPassword}>
                            <label className="hd-form-group">
                                <span>Mật khẩu hiện tại</span>
                                <input
                                    type="password"
                                    value={currentPassword}
                                    onChange={(e) => setCurrentPassword(e.target.value)}
                                    required
                                />
                            </label>
                            <label className="hd-form-group">
                                <span>Mật khẩu mới</span>
                                <input
                                    type="password"
                                    value={newPassword}
                                    onChange={(e) => setNewPassword(e.target.value)}
                                    required
                                />
                            </label>
                            <label className="hd-form-group">
                                <span>Xác nhận mật khẩu mới</span>
                                <input
                                    type="password"
                                    value={confirmPassword}
                                    onChange={(e) => setConfirmPassword(e.target.value)}
                                    required
                                />
                            </label>

                            {error && <p className="hd-form-error">{error}</p>}
                            {success && <p className="hd-form-success">{success}</p>}

                            <div className="hd-modal-actions">
                                <button
                                    type="button"
                                    className="hd-btn hd-btn-cancel"
                                    onClick={() => setPwModalOpen(false)}
                                    disabled={loading}
                                >
                                    Hủy
                                </button>
                                <button
                                    type="submit"
                                    className="hd-btn hd-btn-primary"
                                    disabled={loading}
                                >
                                    {loading ? 'Đang lưu...' : 'Xác nhận'}
                                </button>
                            </div>
                        </form>
                    </div>
                </div>
            )}
        </>
    );
};

export default Header;

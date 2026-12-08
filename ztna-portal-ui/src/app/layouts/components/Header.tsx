import React, { useState, useRef, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { Shield, ChevronDown, LogOut, KeyRound, Menu } from 'lucide-react';
import { logout } from '@/shared/utils/auth';
import { ChangePasswordModal } from '@/features/account';
import './Header.css';

interface HeaderProps {
    /** Có thì hiện nút mở menu trên màn hình nhỏ (chỉ trang quản trị có sidebar). */
    onMenuClick?: () => void;
}

const Header: React.FC<HeaderProps> = ({ onMenuClick }) => {
    const navigate = useNavigate();
    const [dropdownOpen, setDropdownOpen] = useState(false);
    const [passwordOpen, setPasswordOpen] = useState(false);
    const dropdownRef = useRef<HTMLDivElement>(null);

    const username = localStorage.getItem('username') || 'Người dùng';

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
        await logout();
        navigate('/login');
    };

    return (
        <header className="hd-header">
            <div className="hd-left">
                {onMenuClick && (
                    <button className="hd-menu-btn" onClick={onMenuClick} aria-label="Mở menu">
                        <Menu size={22} />
                    </button>
                )}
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
                    <ChevronDown size={16} className={`hd-chevron ${dropdownOpen ? 'hd-chevron-open' : ''}`} />
                </div>
                {dropdownOpen && (
                    <div className="hd-dropdown">
                        <button className="hd-dropdown-item" onClick={() => { setDropdownOpen(false); setPasswordOpen(true); }}>
                            <KeyRound size={16} />
                            <span>Đổi mật khẩu</span>
                        </button>
                        <button className="hd-dropdown-item hd-dropdown-danger" onClick={handleLogout}>
                            <LogOut size={16} />
                            <span>Đăng xuất</span>
                        </button>
                    </div>
                )}
            </div>
            <ChangePasswordModal isOpen={passwordOpen} onClose={() => setPasswordOpen(false)} />
        </header>
    );
};

export default Header;
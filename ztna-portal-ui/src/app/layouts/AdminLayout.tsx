import { useEffect, useState } from 'react';
import { Outlet, useLocation } from 'react-router-dom';
import Header from './components/Header';
import Sidebar from './components/Sidebar';
import './styles/AdminLayout.css';

const AdminLayout = () => {
    const [collapsed, setCollapsed] = useState(false);
    const [mobileOpen, setMobileOpen] = useState(false);
    const location = useLocation();

    useEffect(() => {
        setMobileOpen(false);
    }, [location.pathname, location.search]);

    return (
        <div className="ml-layout">
            <Header onMenuClick={() => setMobileOpen(true)} />
            <div className="ml-body">
                {mobileOpen && <div className="ml-backdrop" onClick={() => setMobileOpen(false)} />}
                <Sidebar
                    collapsed={collapsed}
                    mobileOpen={mobileOpen}
                    onToggle={() => setCollapsed(!collapsed)}
                />
                <main className="ml-content">
                    <div className="ml-content-inner">
                        <Outlet />
                    </div>
                </main>
            </div>
        </div>
    );
};

export default AdminLayout;

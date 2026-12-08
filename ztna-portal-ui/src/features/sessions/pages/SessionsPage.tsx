import { useCallback, useEffect, useMemo, useState } from 'react';
import { Activity, PlugZap, RefreshCw } from 'lucide-react';
import { SearchBar } from '@/components/common/SearchBar';
import { getErrorMessage } from '@/shared/utils/errorMessage';
import { sessionApi, type ActiveSession } from '../api/sessionApi';
import '@/shared/styles/AdminPage.css';

const REFRESH_MS = 5_000;

const formatBytes = (n: number): string => {
    if (n < 1024) return `${n} B`;
    if (n < 1024 * 1024) return `${(n / 1024).toFixed(1)} KB`;
    return `${(n / 1024 / 1024).toFixed(1)} MB`;
};

const formatDuration = (from: string, now: number): string => {
    const sec = Math.max(0, Math.floor((now - new Date(from).getTime()) / 1000));
    const h = Math.floor(sec / 3600);
    const m = Math.floor((sec % 3600) / 60);
    const s = sec % 60;
    return h > 0 ? `${h}g ${m}p` : m > 0 ? `${m}p ${s}s` : `${s}s`;
};

/** Các kết nối TCP đang đi qua ZTNA; quản trị viên có thể ngắt từng phiên. */
export const SessionsPage = () => {
    const [sessions, setSessions] = useState<ActiveSession[]>([]);
    const [isLoading, setIsLoading] = useState(true);
    const [error, setError] = useState('');
    const [search, setSearch] = useState('');
    const [now, setNow] = useState(() => Date.now());
    const [terminating, setTerminating] = useState<string | null>(null);

    const load = useCallback(async () => {
        try {
            setSessions(await sessionApi.getActiveSessions());
            setError('');
        } catch (err) {
            setError(getErrorMessage(err, 'Không tải được danh sách phiên').message);
        } finally {
            setIsLoading(false);
            setNow(Date.now());
        }
    }, []);

    useEffect(() => {
        load();
        const timer = setInterval(load, REFRESH_MS);
        return () => clearInterval(timer);
    }, [load]);

    const filtered = useMemo(() => {
        const q = search.trim().toLowerCase();
        if (!q) return sessions;
        return sessions.filter(s =>
            [s.username, s.fullName, s.resourceName, s.connectorName, s.clientIp]
                .some(v => v?.toLowerCase().includes(q)));
    }, [sessions, search]);

    const handleTerminate = async (s: ActiveSession) => {
        if (!window.confirm(`Ngắt phiên của "${s.username}" tới "${s.resourceName}"?`)) return;
        setTerminating(s.streamId);
        try {
            await sessionApi.terminate(s.streamId);
            setSessions(prev => prev.filter(x => x.streamId !== s.streamId));
        } catch (err) {
            alert(getErrorMessage(err, 'Không ngắt được phiên').message);
            load();
        } finally {
            setTerminating(null);
        }
    };

    return (
        <div className="ap-container">
            <div className="ap-header">
                <h1 className="ap-title" style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
                    <Activity size={24} /> Phiên đang hoạt động
                </h1>
                <p className="ap-subtitle">Mỗi dòng là một kết nối TCP đang đi qua ZTNA. Tự cập nhật mỗi 5 giây.</p>
            </div>

            <div className="ap-toolbar">
                <SearchBar value={search} onChange={setSearch} placeholder="Tìm theo người dùng, ứng dụng, IP..." />
                <button className="ap-btn" onClick={load}><RefreshCw size={16} /> Làm mới</button>
            </div>

            {error && <div className="ap-error">{error}</div>}

            <div className="ap-table-wrapper">
                <table className="ap-table">
                    <thead>
                        <tr>
                            <th>Người dùng</th>
                            <th>Ứng dụng</th>
                            <th>Connector</th>
                            <th>IP máy người dùng</th>
                            <th>Bắt đầu</th>
                            <th>Thời lượng</th>
                            <th>Gửi / Nhận</th>
                            <th style={{ textAlign: 'right' }}>Ngắt</th>
                        </tr>
                    </thead>
                    <tbody>
                        {isLoading ? (
                            <tr><td colSpan={8} className="ap-empty">Đang tải...</td></tr>
                        ) : filtered.length === 0 ? (
                            <tr><td colSpan={8} className="ap-empty">Không có phiên nào đang mở.</td></tr>
                        ) : filtered.map(s => (
                            <tr key={s.streamId}>
                                <td>
                                    <div style={{ fontWeight: 500 }}>{s.username}</div>
                                    {s.fullName && <div className="ap-muted" style={{ fontSize: 12 }}>{s.fullName}</div>}
                                </td>
                                <td>{s.resourceName}</td>
                                <td className="ap-muted">{s.connectorName || '—'}</td>
                                <td><code>{s.clientIp || '—'}</code></td>
                                <td className="ap-muted">{new Date(s.openedAt).toLocaleTimeString('vi-VN')}</td>
                                <td>{formatDuration(s.openedAt, now)}</td>
                                <td className="ap-muted">{formatBytes(s.bytesToApp)} / {formatBytes(s.bytesFromApp)}</td>
                                <td>
                                    <div className="ap-actions">
                                        <button
                                            className="ap-icon-btn danger"
                                            title="Ngắt phiên"
                                            disabled={terminating === s.streamId}
                                            onClick={() => handleTerminate(s)}
                                        >
                                            <PlugZap size={18} />
                                        </button>
                                    </div>
                                </td>
                            </tr>
                        ))}
                    </tbody>
                </table>
            </div>
        </div>
    );
};

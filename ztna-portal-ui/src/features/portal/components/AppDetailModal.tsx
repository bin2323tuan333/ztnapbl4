import { useEffect, useState } from 'react';
import type { Resource } from '../types';
import Modal from '@/components/common/Modal';
import { ExternalLink, Monitor, Database, Globe, Terminal } from 'lucide-react';
import { AGENT_URL } from '@/shared/utils/config';
import { getRequest } from '@/shared/utils/apiClient';

interface Props {
    resource: Resource | null;
    isOpen: boolean;
    onClose: () => void;
}

const OPEN_URL = `${AGENT_URL}/open`;

export const AppDetailModal = ({ resource, isOpen, onClose }: Props) => {
    const [loading, setLoading] = useState(false);
    const [status, setStatus] = useState<{ type: 'success' | 'error'; message: string } | null>(null);

    useEffect(() => {
        if (isOpen) setStatus(null);
    }, [isOpen, resource?.id]);

    if (!resource) return null;

    const getIcon = () => {
        switch (resource.type) {
            case 'ssh': return <Terminal size={40} />;
            case 'mysql':
            case 'postgres':
            case 'redis': return <Database size={40} />;
            case 'web': return <Globe size={40} />;
            default: return <Monitor size={40} />;
        }
    };

    const handleAccess = async () => {
        setLoading(true);
        setStatus(null);
        try {
            // Gọi một API bất kỳ để access token được làm mới nếu đã hết hạn, rồi mới chuyển cho Agent
            await getRequest('/api/v1/users/me');
            const jwt = localStorage.getItem('accessToken') || '';
            const url = `${OPEN_URL}?appId=${encodeURIComponent(resource.id)}&type=${encodeURIComponent(resource.type)}`;

            let res: Response;
            try {
                res = await fetch(url, { headers: { Authorization: `Bearer ${jwt}` } });
            } catch {
                throw new Error(`Không kết nối được Agent (${AGENT_URL}). Hãy kiểm tra Agent đã chạy trên máy này chưa.`);
            }
            const data = await res.json().catch(() => ({}));

            if (res.ok && data.status === 'success') {
                setStatus({ type: 'success', message: `Đã mở "${resource.name}" tại 127.0.0.1:${data.port}` });
            } else {
                throw new Error(data.error || data.message || `Agent trả lỗi HTTP ${res.status}`);
            }
        } catch (err) {
            setStatus({
                type: 'error',
                message: err instanceof Error ? err.message : 'Lỗi không xác định',
            });
        } finally {
            setLoading(false);
        }
    };

    return (
        <Modal isOpen={isOpen} onClose={onClose} title="Chi tiết ứng dụng">
            <div style={{ textAlign: 'center', padding: '10px 0' }}>
                <div style={{ width: 80, height: 80, borderRadius: 20, backgroundColor: '#e0f2fe', color: '#0284c7', display: 'flex', alignItems: 'center', justifyContent: 'center', margin: '0 auto 20px auto' }}>
                    {getIcon()}
                </div>
                <h2 style={{ margin: '0 0 10px 0', color: '#1f2937' }}>{resource.name}</h2>
                <p style={{ color: '#6b7280', marginBottom: 20 }}>{resource.description || 'Không có mô tả cho ứng dụng này.'}</p>

                {status && (
                    <div style={{ marginBottom: 16, padding: 12, borderRadius: 8, backgroundColor: status.type === 'success' ? '#dcfce7' : '#fee2e2', color: status.type === 'success' ? '#166534' : '#991b1b', fontSize: 14, wordBreak: 'break-word' }}>
                        {status.type === 'success' ? '✅ ' : '❌ '} {status.message}
                    </div>
                )}

                <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
                    <button onClick={handleAccess} disabled={!resource.enabled || loading} style={{ padding: 12, background: resource.enabled && !loading ? '#0284c7' : '#9ca3af', color: 'white', border: 'none', borderRadius: 8, fontSize: 15, fontWeight: 500, cursor: resource.enabled && !loading ? 'pointer' : 'not-allowed', display: 'flex', justifyContent: 'center', alignItems: 'center', gap: 8 }}>
                        <ExternalLink size={18} />
                        {loading ? 'Đang kết nối...' : 'Truy cập ứng dụng'}
                    </button>
                    <button onClick={onClose} style={{ padding: 12, background: 'transparent', color: '#6b7280', border: 'none', fontSize: 15, cursor: 'pointer', marginTop: -4 }}>
                        Đóng
                    </button>
                </div>
            </div>
        </Modal>
    );
};
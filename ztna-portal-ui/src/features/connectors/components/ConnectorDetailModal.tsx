import { useState, useEffect } from 'react';
import { X, Clock, Info, Link } from 'lucide-react';
import { connectorApi, type ConnectorDetail } from '../api/connectorApi';
import { ConnectorIcon } from './ConnectorIcon';
import '../styles/ConnectorDetailModal.css';

interface Props {
    isOpen: boolean;
    onClose: () => void;
    connectorId: string | null;
}

export const ConnectorDetailModal = ({ isOpen, onClose, connectorId }: Props) => {
    const [detail, setDetail] = useState<ConnectorDetail | null>(null);
    const [isLoading, setIsLoading] = useState(false);
    const [error, setError] = useState('');

    useEffect(() => {
        let isMounted = true;
        if (isOpen && connectorId) {
            setIsLoading(true);
            setError('');
            connectorApi.getConnectorById(connectorId)
                .then(data => { if (isMounted) setDetail(data); })
                .catch(err => { if (isMounted) setError(err.message || 'Lỗi tải chi tiết'); })
                .finally(() => { if (isMounted) setIsLoading(false); });
        } else {
            setDetail(null);
        }
        return () => { isMounted = false; };
    }, [isOpen, connectorId]);

    if (!isOpen) return null;

    const formatDate = (dateString?: string) => {
        if (!dateString) return 'N/A';
        return new Date(dateString).toLocaleString('vi-VN');
    };

    return (
        <div className="modal-overlay" onClick={onClose}>
            <div className="detail-modal-content" onClick={e => e.stopPropagation()}>
                <div className="detail-modal-header">
                    <div className="detail-modal-title">
                        <ConnectorIcon size={24} />
                        <div>
                            <h2>{isLoading ? 'Đang tải...' : (detail?.name || 'Chi tiết Connector')}</h2>
                            {!isLoading && detail && (<>
                                <span className="status-badge" data-active={detail.enabled}>
                                    {detail.enabled ? 'Bật' : 'Tắt'}
                                </span>
                                <span className="status-badge" data-active={detail.online} style={{ marginLeft: 8 }}>
                                    {detail.online ? 'Online' : 'Offline'}
                                </span>
                            </>)}
                        </div>
                    </div>
                    <button className="modal-close-btn" onClick={onClose}><X size={20} /></button>
                </div>

                {isLoading && <div style={{ padding: '40px', textAlign: 'center' }}>Đang tải dữ liệu...</div>}
                {error && <div style={{ padding: '40px', color: 'red', textAlign: 'center' }}>{error}</div>}

                {!isLoading && !error && detail && (
                    <div className="detail-modal-body">
                        <p className="section-title"><Info size={16} /> Cấu hình kết nối</p>

                        <div className="info-item" style={{ marginBottom: '16px' }}>
                            <span className="info-label"><Link size={14} /> Connection String</span>
                            <div className="description-box font-mono" style={{ marginTop: '8px' }}>
                                {detail.connectionString}
                            </div>
                        </div>

                        {detail.online && (
                            <div className="info-item" style={{ marginBottom: '16px' }}>
                                <span className="info-label">Đang kết nối</span>
                                <div style={{ marginTop: '8px', fontSize: 14 }}>
                                    Từ {detail.remoteIp || 'không rõ'} · lúc {formatDate(detail.connectedSince ?? undefined)}
                                </div>
                            </div>
                        )}

                        <div className="metadata-footer">
                            <div className="meta-item"><Clock size={14} /> <span>Tạo: {formatDate(detail.createdAt)}</span></div>
                            <div className="meta-item"><Clock size={14} /> <span>Cập nhật: {formatDate(detail.updatedAt)}</span></div>
                        </div>
                    </div>
                )}
            </div>
        </div>
    );
};
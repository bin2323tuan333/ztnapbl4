import { deleteRequest, getRequest } from '@/shared/utils/apiClient';

export interface ActiveSession {
    streamId: string;
    userId: string;
    username: string;
    fullName: string | null;
    resourceId: string;
    resourceName: string;
    connectorName: string | null;
    clientIp: string | null;
    openedAt: string;
    bytesToApp: number;
    bytesFromApp: number;
}

export const sessionApi = {
    getActiveSessions: (): Promise<ActiveSession[]> => getRequest('/api/v1/admin/sessions'),
    terminate: (streamId: string): Promise<void> => deleteRequest(`/api/v1/admin/sessions/${encodeURIComponent(streamId)}`),
};

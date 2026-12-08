package com.example.ztna_server.service;

import com.example.ztna_server.dto.response.session.ActiveSessionResponse;
import com.example.ztna_server.entity.Connector;
import com.example.ztna_server.entity.Resource;
import com.example.ztna_server.entity.User;
import com.example.ztna_server.enums.Decision;
import com.example.ztna_server.exception.AppException;
import com.example.ztna_server.exception.ErrorCode;
import com.example.ztna_server.repository.ConnectorRepository;
import com.example.ztna_server.repository.ResourceRepository;
import com.example.ztna_server.repository.UserRepository;
import com.example.ztna_server.runtime.session.SessionContext;
import com.example.ztna_server.runtime.session.SessionManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** Cho admin xem các phiên đang mở và ngắt tay một phiên. */
@Service
@RequiredArgsConstructor
public class SessionAdminService {

    private final SessionManager sessionManager;
    private final SessionLifecycleService sessionLifecycleService;
    private final UserRepository userRepository;
    private final ResourceRepository resourceRepository;
    private final ConnectorRepository connectorRepository;
    private final AccessLogService accessLogService;

    @Transactional(readOnly = true)
    public List<ActiveSessionResponse> getActiveSessions() {
        return sessionManager.getAll().stream()
                .sorted(Comparator.comparing(SessionContext::getOpenedAt).reversed())
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public void terminate(String streamId) {
        SessionContext session = sessionManager.get(streamId);
        if (session == null || !sessionLifecycleService.closeSession(streamId, "ADMIN_TERMINATED")) {
            throw new AppException(ErrorCode.SESSION_NOT_FOUND);
        }
        User user = find(userRepository, session.getUserId());
        Resource resource = find(resourceRepository, session.getResourceId());
        Connector connector = find(connectorRepository, session.getConnectorId());
        accessLogService.log(
                user != null ? user.getId() : null,
                session.getClientIp(),
                user != null ? user.getFullName() : "Unknown",
                resource != null ? resource.getId() : null,
                resource != null ? resource.getName() : session.getResourceId(),
                resource != null ? resource.getHost() : null,
                connector != null ? connector.getId() : null,
                connector != null ? connector.getName() : null,
                Decision.DENY,
                "Quản trị viên ngắt phiên");
    }

    private ActiveSessionResponse toResponse(SessionContext s) {
        User user = find(userRepository, s.getUserId());
        Resource resource = find(resourceRepository, s.getResourceId());
        Connector connector = find(connectorRepository, s.getConnectorId());
        return ActiveSessionResponse.builder()
                .streamId(s.getStreamId())
                .userId(s.getUserId())
                .username(user != null ? user.getUsername() : null)
                .fullName(user != null ? user.getFullName() : null)
                .resourceId(s.getResourceId())
                .resourceName(resource != null ? resource.getName() : null)
                .connectorName(connector != null ? connector.getName() : null)
                .clientIp(s.getClientIp())
                .openedAt(s.getOpenedAt())
                .bytesToApp(s.getBytesToConnector())
                .bytesFromApp(s.getBytesToAgent())
                .build();
    }

    private static <T> T find(org.springframework.data.repository.CrudRepository<T, UUID> repo, String id) {
        try {
            return repo.findById(UUID.fromString(id)).orElse(null);
        } catch (Exception e) {
            return null;
        }
    }
}

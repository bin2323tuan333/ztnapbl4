package com.example.ztna_server.service;

import com.example.ztna_server.dto.response.resource.ResourceResponse;
import com.example.ztna_server.entity.Resource;
import com.example.ztna_server.exception.AppException;
import com.example.ztna_server.exception.ErrorCode;
import com.example.ztna_server.mapper.ResourceMapper;
import com.example.ztna_server.repository.ResourceRepository;
import com.example.ztna_server.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ResourceService {

    private final ResourceRepository resourceRepository;
    private final ResourceMapper resourceMapper;
    private final UserRepository userRepository;

    public List<ResourceResponse> getResources() {
        List<Resource> resources  = resourceRepository.findAll();

        return resources.stream()
                .map(resourceMapper::toResourceResponse)
                .toList();
    }

    public List<ResourceResponse> getResourcesByUserId(UUID userId) {
        if (userId == null) {
            throw new AppException(ErrorCode.USER_NOT_FOUND);
        }
        return resourceRepository.findAllByUserId(userId, Instant.now()).stream()
                .map(resourceMapper::toResourceResponse)
                .toList();
    }
}

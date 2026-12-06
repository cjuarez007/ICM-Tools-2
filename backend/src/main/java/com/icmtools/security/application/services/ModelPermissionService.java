package com.icmtools.security.application.services;

import com.icmtools.security.application.dto.ModelPermissionDto;
import com.icmtools.security.infrastructure.ModelPermissionRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ModelPermissionService {

    private final ModelPermissionRepository repository;

    public ModelPermissionService(ModelPermissionRepository repository) {
        this.repository = repository;
    }

    public List<ModelPermissionDto> getModelsByEmail(String email) {
        return repository.ModelPermission(email);
    }

    public boolean hasModelPermission(String model, String email) {
        return getModelsByEmail(email).stream()
                .anyMatch(permission ->
                        permission.getModel() != null
                                && permission.getModel().equalsIgnoreCase(model)
                );
    }
}
package com.icmtools.shared.plantillacorreo.application.services;

import com.icmtools.shared.plantillacorreo.domain.entities.PlantillaCorreo;
import com.icmtools.shared.plantillacorreo.infrastructure.PlantillaCorreoRepository;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class PlantillaCorreoService {

    private final PlantillaCorreoRepository repository;

    public PlantillaCorreoService(PlantillaCorreoRepository repository) {
        this.repository = repository;
    }

    public Optional<PlantillaCorreo> getById(int id) {
        return repository.findById(id);
    }
}
package com.icmtools.shared.plantillacorreo.domain.entities;

public record PlantillaCorreo(
        String destinatarios,
        String cc,
        String asunto,
        String mensaje
) {}
package com.icmtools.mttventradaventas.dto;

import com.fasterxml.jackson.annotation.JsonAlias;

/** Datos del archivo solicitado para MTTV Entrada Ventas. */
public record MttvEntradaVentasInsertDataRequest(
        @JsonAlias("FileType") String fileType,
        @JsonAlias("Extension") String extension) {
}

package com.icmtools.tiendasganadoras.dto;

import com.fasterxml.jackson.annotation.JsonAlias;

/**
 * Datos del archivo que se procesara al migrar la importacion.
 *
 * @param fileType tipo de archivo
 * @param extension extension del archivo
 */
public record TiendasGanadorasInsertDataRequest(
        @JsonAlias("FileType") String fileType,
        @JsonAlias("Extension") String extension) {
}

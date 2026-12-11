package com.icmtools.tiendasganadoras.dto;

/**
 * Registro de plaza, tienda y concurso obtenido del archivo de importacion.
 *
 * @param plaza identificador de plaza
 * @param tienda identificador de tienda
 * @param concurso identificador de concurso
 */
public record TiendasGanadorasRegistro(String plaza, String tienda, String concurso) {
}

package com.icmtools.backend.services;

import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;

import com.icmtools.backend.config.PostgresConnectionFactory;

/**
 * Equivalente a BulkInserts del legado: copia los catalogos del modelo ICM
 * (CatEnfoqueTipos y CfgStoreHierarchy) hacia las tablas de PostgreSQL
 * Enfoque_CatEnfoqueTipos y Enfoque_CfgStoreHierarchy.
 */
@Service
public class CatalogImportService {

    private static final Logger LOGGER = LoggerFactory.getLogger(CatalogImportService.class);

    private final JdbcTemplate pgsql;
    private final JdbcTemplate icm;

    public CatalogImportService(PostgresConnectionFactory connectionFactory,
                                @Nullable @Qualifier("icmJdbcTemplate") JdbcTemplate icm) {
        this.pgsql = new JdbcTemplate(connectionFactory.createDataSource());
        this.icm = icm;
    }

    public void importarCatalogosEnfoque(String modelo) {
        if (icm == null) {
            LOGGER.warn("Base ICM no configurada (icmtools.icm.url); se omite la importacion de catalogos.");
            return;
        }
        importar(modelo, "CatEnfoqueTipos", List.of("Codigo", "Descripcion"),
                "Enfoque_CatEnfoqueTipos", List.of("Codigo", "Descripcion"));
        importar(modelo, "CfgStoreHierarchy", List.of("IDStore", "IDSociety", "IDPersonalDivision"),
                "Enfoque_CfgStoreHierarchy", List.of("IDStore", "IDSociety", "IDPersonalDivision"));
    }

    private void importar(String modelo, String tablaIcm, List<String> columnasIcm,
                          String tablaPgr, List<String> columnasPgr) {
        String select = "SELECT " + String.join(", ", columnasIcm) + " FROM " + modelo + "." + tablaIcm;
        List<Map<String, Object>> rows = icm.queryForList(select);

        pgsql.update("TRUNCATE TABLE public.\"" + tablaPgr + "\"");

        String placeholders = String.join(", ", columnasPgr.stream().map(c -> "?").toList());
        String quotedColumns = String.join(", ", columnasPgr.stream().map(c -> "\"" + c + "\"").toList());
        String insert = "INSERT INTO public.\"" + tablaPgr + "\" (" + quotedColumns + ") VALUES (" + placeholders + ")";

        List<Object[]> batch = rows.stream()
                .map(row -> columnasIcm.stream().map(row::get).toArray())
                .toList();
        pgsql.batchUpdate(insert, batch);
    }
}

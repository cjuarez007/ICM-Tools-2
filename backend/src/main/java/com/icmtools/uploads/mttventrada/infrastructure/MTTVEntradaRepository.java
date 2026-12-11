package com.icmtools.uploads.mttventrada.infrastructure;

import com.icmtools.uploads.mttventrada.application.dto.MTTVEntradaResultDto;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class MTTVEntradaRepository {

    private final JdbcTemplate jdbcTemplate;

    public MTTVEntradaRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<MTTVEntradaResultDto> insert(
            String data,
            String catPlazaTable,
            String catStoreTable,
            String catWageTypeTable,
            String cfgStoreHierarchyTable) {

        String sql = """
                SELECT *
                FROM public.femcoepsap_z_mt_inc_variable_entrada(
                    ?::json,
                    ?::json,
                    ?::json,
                    ?::json,
                    ?::json
                )
                """;

        return jdbcTemplate.query(
                sql,
                new DataClassRowMapper<>(MTTVEntradaResultDto.class),
                data,
                catPlazaTable,
                catStoreTable,
                catWageTypeTable,
                cfgStoreHierarchyTable
        );
    }
}
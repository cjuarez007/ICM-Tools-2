package com.icmtools.uploads.mttventrada.infrastructure.config;

import com.icmtools.shared.file.infrastructure.config.ColumnDefinition;
import com.icmtools.shared.file.infrastructure.config.ColumnType;
import com.icmtools.shared.file.infrastructure.config.FileValidationConfig;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class MTTVEntradaFile {

    public FileValidationConfig getConfig() {
        return new FileValidationConfig(
                List.of(
                        new ColumnDefinition(
                                "CASOTABULADOR", //nombrecolumna
                                ColumnType.STRING, //tipo de datos por enum
                                false, // puede ser nulo????
                                true, // es campo requerido???
                                List.of() // formato de fecha, revisar DateTimeFormatter de java21 para obtener la fecha dependiendo la necesidada
                        ),
                        new ColumnDefinition(
                                "CRPLAZA A",
                                ColumnType.STRING,
                                false,
                                true,
                                List.of()
                        ),
                        new ColumnDefinition(
                                "CRTIENDA_A",
                                ColumnType.STRING,
                                false,
                                true,
                                List.of()
                        ),
                        new ColumnDefinition(
                                "CRPLAZA_B",
                                ColumnType.STRING,
                                false,
                                true,
                                List.of()
                        ),
                        new ColumnDefinition(
                                "CRTIENDA_B",
                                ColumnType.STRING,
                                false,
                                true,
                                List.of()
                        ),
                        new ColumnDefinition(
                                "BEGDA",
                                ColumnType.DATE,
                                false,
                                true,
                                List.of("M/d/yyyy")
                        ),
                        new ColumnDefinition(
                                "ENDDA",
                                ColumnType.DATE,
                                false,
                                true,
                                List.of("M/d/yyyy")
                        ),
                        new ColumnDefinition(
                                "LGART",
                                ColumnType.STRING,
                                false,
                                true,
                                List.of()
                        )
                ), false
        );
    }
}
package com.icmtools.uploads.mttventrada.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.icmtools.integrations.icm.application.services.IcmTableService;
import com.icmtools.integrations.pgp.application.services.EnvioPGPService;
import com.icmtools.security.domain.entities.User;
import com.icmtools.shared.excel.application.services.ExcelService;
import com.icmtools.shared.file.application.dto.FileOperationResponse;
import com.icmtools.shared.file.application.importer.FileImportException;
import com.icmtools.shared.file.application.importer.FileImporter;
import com.icmtools.shared.file.infrastructure.config.FileOperationConfig;
import com.icmtools.shared.file.infrastructure.config.FileOperationRegistry;
import com.icmtools.shared.services.SharedService;
import com.icmtools.uploads.mttventrada.application.dto.MTTVEntradaDto;
import com.icmtools.uploads.mttventrada.application.dto.MTTVEntradaMessageDto;
import com.icmtools.uploads.mttventrada.application.dto.MTTVEntradaResultDto;
import com.icmtools.uploads.mttventrada.infrastructure.MTTVEntradaRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Service
public class MTTVEntradaImporter implements FileImporter {

    private final ObjectMapper objectMapper;
    private final IcmTableService icmTableService;
    private final MTTVEntradaRepository mttvEntradaRepository;
    private final ExcelService excelService;
    private final FileOperationRegistry registry;
    private final EnvioPGPService envioPGPService;
    private final SharedService sharedService;

    private static final String OPERATION = "mttventrada";

    public MTTVEntradaImporter(ObjectMapper objectMapper, IcmTableService icmTableService,
                               MTTVEntradaRepository mttvEntradaRepository, ExcelService excelService,
                                FileOperationRegistry registry, EnvioPGPService envioPGPService,
                               SharedService sharedService) {
        this.objectMapper = objectMapper;
        this.icmTableService=icmTableService;
        this.mttvEntradaRepository=mttvEntradaRepository;
        this.excelService=excelService;
        this.registry=registry;
        this.envioPGPService=envioPGPService;
        this.sharedService=sharedService;
    }

    @Override
    public String getOperation() {
        return OPERATION;
    }

    @Override
    public FileOperationResponse importFile(List<Object[]> records, User user, String sociedad, String divisionPersonal) {
        try {

            FileOperationConfig config = registry.get(OPERATION);
            List<MTTVEntradaDto> jTable = new ArrayList<>();

            for (Object[] row : records) {
                MTTVEntradaDto registro = new MTTVEntradaDto(
                        Objects.toString(row[0], ""), // CASOTABULADOR
                        Objects.toString(row[1], ""), // PLAZA_A
                        Objects.toString(row[2], ""), // CRTIENDA_A
                        Objects.toString(row[3], ""), // PLAZA_B
                        Objects.toString(row[4], ""), // CRTIENDA_B
                        Objects.toString(row[5], ""), // BEGDA
                        Objects.toString(row[6], ""), // ENDDA
                        Objects.toString(row[7], "")  // LGART
                );

                jTable.add(registro);
            }

            String jsonTable = objectMapper.writeValueAsString(jTable);

            //consultas icm
            String epsapCatPlaza= icmTableService.getTableAsJson("CatPlaza",List.of("IDPlaza","Description","IDStatus"),user.model());
            String epsapCatStore = icmTableService.getTableAsJson("CatStore", List.of("IDStore", "Description", "ID5"), user.model());
            String epsapCatWageType = icmTableService.getTableAsJson("CatWageType", List.of("IDWageType", "Description"), user.model());
            String epsapCfgStoreHierarchy = icmTableService.getTableAsJson("CfgStoreHierarchy", List.of("IDStore", "IDZone", "IDSociety", "IDPersonalDivision"), user.model());

            //postgreSQL. lo que en legacy esta como success
            List<MTTVEntradaResultDto> result =mttvEntradaRepository.insert(jsonTable, epsapCatPlaza, epsapCatStore, epsapCatWageType, epsapCfgStoreHierarchy);

            String filePath= null;

            if (!result.isEmpty()) {
                filePath = excelService.buildXlsx(result,config.directory());
            }

            if (jTable.size() != result.size()){
                envioPGPService.envio(OPERATION, user);
            }

            MTTVEntradaMessageDto rtable= mostrarMensaje(result,filePath,jTable.size());

            return new FileOperationResponse(true, rtable.tbody(),filePath, rtable.scenario());

        } catch (Exception e) {
            throw new FileImportException(e);
        }
    }


    public MTTVEntradaMessageDto mostrarMensaje(
            List<MTTVEntradaResultDto> success,
            String filePath,
            int rowCount
    ) {
        String tBody;
        int scenario;

        if (rowCount > 0 && rowCount == success.size()) {
            tBody = """
            <tr>
                <td>Error al ejecutar el proceso de importación del archivo de MultiTienda Variable Entrada</td>
                <td>No se encontró información válida para importar<br>
                    Por favor verifique la información del archivo
                </td>
            </tr>
            """;

            scenario = 3;
            return new MTTVEntradaMessageDto(scenario,sharedService.tableBuilder(tBody, 1));
        }

        if (rowCount > 0 && filePath == null) {
            tBody = """
            <tr>
                <td>Ejecución Completada Exitosamente</td>
                <td>Se ejecutó correctamente el proceso externo
                    <br><strong>Carga de MultiTienda Variable Entrada</strong>
                </td>
            </tr>
            """;

            scenario = 1;
        } else {
            tBody = """
            <tr>
                <td>Ejecución Completada Parcialmente</td>
                <td>Se ejecutó parcialmente el proceso externo
                    <br><strong>Carga de MultiTienda Variable Entrada, por favor revise el archivo descargado para validar errores</strong>
                </td>
            </tr>
            """;

            scenario = 2;
        }
        return new MTTVEntradaMessageDto(scenario,sharedService.tableBuilder(tBody, 3));
    }
}
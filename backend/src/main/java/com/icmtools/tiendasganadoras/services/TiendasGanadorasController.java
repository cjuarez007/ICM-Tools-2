package com.icmtools.tiendasganadoras.services;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import javax.sql.DataSource;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.icmtools.backend.appcode.Log;
import com.icmtools.backend.appcode.User;
import com.icmtools.backend.customservice.EnvioPGPClass;
import com.icmtools.backend.customservice.FileClass;
import com.icmtools.shared.services.SharedController;
import com.icmtools.files.application.services.FileService;
import com.icmtools.files.application.services.FileService.FileTemplate;
import org.springframework.context.annotation.Bean;
import com.icmtools.integrations.application.services.IcmTableService;
import com.icmtools.tiendasganadoras.dto.TiendasGanadorasInsertDataRequest;
import com.icmtools.tiendasganadoras.dto.Registro;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Lazy;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/tiendasganadoras")
public class TiendasGanadorasController {

    @Bean
    static FileTemplate plantillaTiendasGanadoras() {
        return new FileTemplate("TiendasGanadoras", FileTemplate.Access.SESSION);
    }

    private final Log log;
    private final SharedController sharedController;
    private final FileService fileService;
    private final IcmTableService icmTableService;
    private final ObjectMapper objectMapper;
    private final DataSource dataSource;
    private final ObjectProvider<EnvioPGPClass> envios;
    private final Path uploadFolder;
    private final String loginPage;
    private final FileClass fileClass = new FileClass();

    public TiendasGanadorasController(
            @Lazy Log log,
            ObjectProvider<EnvioPGPClass> envios,
            DataSource dataSource,
            SharedController sharedController,
            FileService fileService,
            IcmTableService icmTableService,
            ObjectMapper objectMapper,
            @Value("${app.uploaded-files-dir:./data/UploadedFiles}") String uploadedFilesDirectory,
            @Value("${LoginPage}") String loginPage) {

        this.log = log;
        this.sharedController = sharedController;
        this.fileService = fileService;
        this.objectMapper = objectMapper;
        this.dataSource = dataSource;
        this.envios = envios;
        this.uploadFolder = Path.of(uploadedFilesDirectory).resolve("TiendasGanadoras");
        this.loginPage = loginPage;
        this.icmTableService = icmTableService;
    }

    /**
     * Envia la informacion de Tiendas Ganadoras mediante el servicio PGP y SFTP.
     *
     * @throws SQLException si falla el registro del envio
     * @throws IllegalStateException si falla el envio o el usuario de sesion es incompatible
     */
    private void sendSftp() throws SQLException {
        EnvioPGPClass envio = envios.getObject();
        envio.setPantalla(EnvioPGPClass.enuPantalla.TiendasGanadoras);
        envio.enviar();
    }

    /**
     * Carga la informacion mediante el procedimiento PostgreSQL tiendasganadoras_cargar.
     *
     * @throws SQLException si falla la conexion o la ejecucion del procedimiento
     */
    private void cargarInformacion() throws SQLException {
        final String sql = "CALL tiendasganadoras_cargar();";
        try (Connection connection = dataSource.getConnection();
                PreparedStatement command = connection.prepareStatement(sql)) {
            command.execute();
        }
    }

    /**
     * Ejecuta la validacion de la precarga con los registros y la jerarquia en formato JSON.
     *
     * @param connection conexion abierta a PostgreSQL
     * @param jsonTable registros del archivo serializados como JSON
     * @param epsapTable jerarquia ICM serializada como JSON
     * @return resultado booleano de la funcion de validacion
     * @throws SQLException si falla la consulta o no devuelve un resultado booleano
     */
    private boolean validarArchivo(Connection connection, String jsonTable, String epsapTable) throws SQLException {
        String sql = "SELECT public.FEMCOEPSAP_Validacion_Archivo_TiendasGanadoresCC(CAST(? AS json), CAST(? AS json))";
        try (PreparedStatement command = connection.prepareStatement(sql)) {
            command.setString(1, jsonTable);
            command.setString(2, epsapTable);
            try (ResultSet result = command.executeQuery()) {
                if (!result.next()) {
                    throw new SQLException("La validacion del archivo no devolvio un resultado");
                }
                boolean success = result.getBoolean(1);
                if (result.wasNull()) {
                    throw new SQLException("La validacion del archivo devolvio un resultado nulo");
                }
                return success;
            }
        }
    }

    /**
     * Comprueba si la precarga contiene al menos un registro con estado valido.
     *
     * @param connection conexion abierta a PostgreSQL
     * @return true si existe un registro con ValStatus igual a 1
     * @throws SQLException si falla la consulta
     */
    private boolean hayRegistrosImportados(Connection connection) throws SQLException {
        String sql = "SELECT \"Tienda\", \"Concurso\", \"ValDescripcion\", \"ValStatus\" "
                + "FROM tiendasganadoras_precarga WHERE \"ValStatus\" = '1' LIMIT 1";
        try (PreparedStatement command = connection.prepareStatement(sql);
                ResultSet result = command.executeQuery()) {
            return result.next();
        }
    }

    /**
     * Obtiene todos los registros invalidos de la precarga para el reporte posterior.
     *
     * @param connection conexion abierta a PostgreSQL
     * @return filas con los valores originales y nombres de las columnas consultadas
     * @throws SQLException si falla la consulta o lectura de los registros
     */
    private List<Map<String, Object>> obtenerRegistrosInvalidos(Connection connection) throws SQLException {
        String sql = "SELECT \"Tienda\", \"Concurso\", \"ValDescripcion\", \"ValStatus\" "
                + "FROM tiendasganadoras_precarga WHERE \"ValStatus\" = '0'";
        List<Map<String, Object>> registros = new ArrayList<>();
        try (PreparedStatement command = connection.prepareStatement(sql);
                ResultSet result = command.executeQuery()) {
            while (result.next()) {
                Map<String, Object> registro = new LinkedHashMap<>();
                registro.put("Tienda", result.getObject("Tienda"));
                registro.put("Concurso", result.getObject("Concurso"));
                registro.put("ValDescripcion", result.getObject("ValDescripcion"));
                registro.put("ValStatus", result.getObject("ValStatus"));
                registros.add(registro);
            }
        }
        return registros;
    }

    /**
     * Recibe los datos del archivo para la importacion de Tiendas Ganadoras.
     * Lee el archivo, consulta la jerarquia en ICM y valida y comprueba la precarga.
     *
     * @param request datos del archivo a procesar
     * @param httpRequest solicitud que contiene la sesion del usuario
     * @return resultado de la importacion y ruta del reporte cuando corresponda
     * @throws ResponseStatusException si falta la sesion o falla el procesamiento
     */
    @PostMapping("/insertdata")
    public ResponseEntity<Map<String, Object>> insertData(
            @RequestBody TiendasGanadorasInsertDataRequest request, HttpServletRequest httpRequest) {
        HttpSession session = httpRequest.getSession(false);
        Object sessionUser = session == null ? null : session.getAttribute("User");
        if (!(sessionUser instanceof User user) || user.getEmail() == null || user.getEmail().isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Se requiere un usuario de sesion con correo");
        }
        try {
            Object[][] excelArray = fileService.getExcelArray(
                    request.fileType(), request.extension(), user.getEmail(), true);
            if (excelArray == null) {
                return ResponseEntity.ok(Map.of("d", false,
                        "r", sharedController.getMessage("Tiendas Ganadoras", "SinRegistros")));
            }

            List<Registro> jTable = new ArrayList<>();
            Set<Registro> registrosUnicos = new HashSet<>();
            for (int row = 1; row < excelArray.length; row++) {
                Object[] celdas = excelArray[row];
                if (celdas == null || celdas.length < 3) {
                    throw new IllegalArgumentException("La fila " + (row + 1) + " debe tener al menos tres columnas");
                }
                String plaza = Objects.toString(celdas[0], "");
                String tienda = Objects.toString(celdas[1], "");
                String concurso = Objects.toString(celdas[2], "");
                if (plaza.isBlank() && tienda.isBlank()) {
                    continue;
                }
                Registro registro = new Registro(plaza, tienda, concurso);
                if (!registrosUnicos.add(registro)) {
                    return ResponseEntity.ok(Map.of("d", false,
                            "r", sharedController.getMessage("Tiendas Ganadoras", "Duplicados")));
                }
                jTable.add(registro);
            }
            if (jTable.isEmpty()) {
                return ResponseEntity.ok(Map.of("d", false,
                        "r", sharedController.getMessage("Tiendas Ganadoras", "SinRegistros")));
            }
            String model = user.getModel();
            if (model == null || model.isBlank()) {
                throw new IllegalStateException("El modelo de ICM del usuario no esta configurado");
            }
            if ("DEBUG".equals(model)) {
                model = "femcoepdev";
            }

            String epsapTable = icmTableService.getTableAsJson("CfgStoreHierarchy",
                    List.of("IDStore", "IDZone", "IDSociety", "IDPersonalDivision"), model);

            String jsonTable = objectMapper.writeValueAsString(jTable);
            boolean success;
            boolean hayRegistros;
            List<Map<String, Object>> xlsx;
            try (Connection connection = dataSource.getConnection()) {
                success = validarArchivo(connection, jsonTable, epsapTable);
                hayRegistros = hayRegistrosImportados(connection);
                xlsx = obtenerRegistrosInvalidos(connection);
            }
            String filePath = null;
            boolean partialC = false;
            if (!xlsx.isEmpty()) {
                filePath = fileService.buildXlsx(xlsx, "TiendasGanadoras");
                partialC = hayRegistros;
            }
            if (!hayRegistros) {
                Map<String, Object> response = new LinkedHashMap<>();
                response.put("d", false);
                response.put("r", sharedController.getMessage("Tiendas Ganadoras", "SinImportacion"));
                response.put("f", filePath);
                return ResponseEntity.ok(response);
            }
            if (success && !partialC) {
                cargarInformacion();
                sendSftp();
                return ResponseEntity.ok(Map.of("d", 1,
                        "r", sharedController.getMessage("Tiendas Ganadoras", "CargaCompleta")));
            }
            if (success && partialC) {
                return ResponseEntity.ok(Map.of("d", 5,
                        "r", sharedController.getMessage("Tiendas Ganadoras", "ProcesoIncompleto"),
                        "f", filePath));
            }
            return ResponseEntity.ok(Map.of("d", false,
                    "r", sharedController.getMessage("Tiendas Ganadoras", "Error",
                            List.of("Plaza", "Tienda", "IDConcurso"),
                            List.of("10CAN DESCRIPCION", "50GLC", "IDConcurso"))));
        } catch (IOException | SQLException | RuntimeException error) {
            try {
                log.insertLog("TiendasGanadorasController", "InsertData",
                        error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage());
            } catch (SQLException | RuntimeException logError) {
                if ((Throwable) logError != (Throwable) error) {
                    error.addSuppressed(logError);
                }
            }
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "No se pudo procesar el archivo de Tiendas Ganadoras", error);
        }
    }

    /**
     * Carga la informacion validada y la envia por SFTP.
     *
     * @param request solicitud con el usuario de sesion
     * @return codigo 2 y mensaje HTML de carga parcial
     * @throws ResponseStatusException si no hay sesion o falla la carga o el envio
     */
    @PostMapping("/uploaddata")
    public ResponseEntity<Map<String, Object>> uploadData(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object sessionUser = session == null ? null : session.getAttribute("User");
        if (sessionUser == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Se requiere iniciar sesion");
        }
        try {
            if (!(sessionUser instanceof User)) {
                throw new IllegalStateException("El atributo User de la sesion tiene un tipo incompatible");
            }
            String mensaje = sharedController.getMessage("Tiendas Ganadoras", "CargaParcial");
            cargarInformacion();
            sendSftp();
            return ResponseEntity.ok(Map.of("d", 2, "r", mensaje));
        } catch (SQLException | RuntimeException error) {
            try {
                log.insertLog("TiendasGanadorasController", "UploadData",
                        error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage());
            } catch (SQLException | RuntimeException logError) {
                if (logError != error) {
                    error.addSuppressed(logError);
                }
            }
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "No se pudo completar la carga de Tiendas Ganadoras", error);
        }
    }

    @PostMapping("/access")
    public ResponseEntity<Map<String, String>> access(HttpServletRequest request) throws SQLException {
        HttpSession session = request.getSession(false);
        Object sessionUser = session == null ? null : session.getAttribute("User");
        if (sessionUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("loginPage", loginPage));
        }
        if (!(sessionUser instanceof User)) {
            throw new IllegalStateException("El atributo User de la sesion tiene un tipo incompatible");
        }
        log.insertLog("TIENDAS GANADORAS", "ACCESO", "Acceso a Tiendas Ganadoras");
        return ResponseEntity.ok(Map.of("loginPage", loginPage));
    }

    @PostMapping(value = "/uploadfile", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadFile(@RequestParam("file") MultipartFile file,
            HttpServletRequest request) throws IOException, SQLException {
        HttpSession session = request.getSession(false);
        Object sessionUser = session == null ? null : session.getAttribute("User");
        if (sessionUser == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Se requiere iniciar sesion");
        }
        if (!(sessionUser instanceof User user)) {
            throw new IllegalStateException("El atributo User de la sesion tiene un tipo incompatible");
        }

        String originalName = file.getOriginalFilename();
        if (originalName == null || originalName.isBlank() || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Debe seleccionar un archivo no vacio");
        }
        String fileName = originalName.replace('\\', '/');
        fileName = fileName.substring(fileName.lastIndexOf('/') + 1);
        String lowerName = fileName.toLowerCase(Locale.ROOT);
        if (!lowerName.endsWith(".xlsx") && !lowerName.endsWith(".csv")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Solo se permiten archivos CSV o XLSX");
        }
        if (file.getSize() > 10L * 1024 * 1024) {
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE, "El archivo supera el limite de 10 MB");
        }

        fileClass.saveUploadedFile(file, uploadFolder.toString(), user.getEmail());
        String safeFileName = fileClass.getSafeFileName(fileName);
        log.insertLog("Tiendas Ganadoras", "Archivo Importado",
                "Archivo de Tiendas Ganadoras importado: " + safeFileName);
        return Map.of("d", true, "r", "Archivo cargado correctamente");
    }
}

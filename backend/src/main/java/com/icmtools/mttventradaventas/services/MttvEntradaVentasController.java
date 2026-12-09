package com.icmtools.mttventradaventas.services;

import com.icmtools.backend.appcode.Log;
import com.icmtools.backend.appcode.User;
import com.icmtools.backend.customservice.EnvioPGPClass;
import com.icmtools.backend.customservice.FileClass;
import com.icmtools.files.application.services.FileService;
import com.icmtools.mttventradaventas.dto.MttvEntradaVentasInsertDataRequest;
import com.icmtools.mttventradaventas.dto.Registro;
import com.icmtools.shared.services.SharedController;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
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

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Controlador Spring equivalente al MTTVEntradaVentasController VB.NET legado. */
@RestController
@RequestMapping("/mttventradaventas")
public class MttvEntradaVentasController {

    private static final String NOMBRE_PANTALLA = "MTTVEntradaVentas";
    private static final String NOMBRE_CARGA = "MultiTienda Variable Entrada Ventas";

    private final Log log;
    private final FileService fileService;
    private final FileClass fileClass;
    private final MttvEntradaVentasService mttvService;
    private final SharedController mensajes;
    private final ObjectProvider<EnvioPGPClass> envios;
    private final Path uploadFolder;
    private final String loginPage;

    public MttvEntradaVentasController(
            @Lazy Log log,
            FileService fileService,
            FileClass fileClass,
            MttvEntradaVentasService mttvService,
            SharedController mensajes,
            ObjectProvider<EnvioPGPClass> envios,
            @Value("${app.uploaded-files-dir:./data/UploadedFiles}") String uploadedFilesDirectory,
            @Value("${LoginPage:/login}") String loginPage) {
        this.log = log;
        this.fileService = fileService;
        this.fileClass = fileClass;
        this.mttvService = mttvService;
        this.mensajes = mensajes;
        this.envios = envios;
        this.uploadFolder = Path.of(uploadedFilesDirectory).resolve(NOMBRE_PANTALLA);
        this.loginPage = loginPage;
    }

    @PostMapping("/access")
    public ResponseEntity<Map<String, String>> access(HttpServletRequest request) throws SQLException {
        User user = usuarioSesion(request);
        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("loginPage", loginPage));
        }
// TODO: Reactivar logs cuando PostgreSQL esté disponible.
        // log.insertLog("MTTV ENTRADA VENTAS", "ACCESO", "Acceso a MTTV Entrada Ventas");
        return ResponseEntity.ok(Map.of("loginPage", loginPage));
    }

    @PostMapping(value = "/uploadfile", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> uploadFile(@RequestParam("file") MultipartFile file,
                                                          HttpServletRequest request) throws IOException, SQLException {
        User user = usuarioSesion(request);
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Se requiere iniciar sesion");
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
// TODO: Reactivar logs de archivo cuando PostgreSQL esté disponible.
        // log.insertLog(NOMBRE_PANTALLA, "Archivo Importado",
        //         "Archivo de MTTV Entrada Ventas importado: " + fileClass.getSafeFileName(fileName));
        return ResponseEntity.ok(Map.of("d", true, "r", "Archivo cargado correctamente"));
    }

    @PostMapping("/insertdata")
    public ResponseEntity<Map<String, Object>> insertData(
            @RequestBody MttvEntradaVentasInsertDataRequest request,
            HttpServletRequest httpRequest) {
        User user = usuarioSesion(httpRequest);
        if (user == null || user.getEmail() == null || user.getEmail().isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "Se requiere un usuario de sesion con correo");
        }

        try {
            Object[][] excelArray = fileService.getExcelArray(
                    limpiarTexto(request.fileType()), limpiarTexto(request.extension()),
                    user.getEmail(), true);
            if (excelArray == null) {
                return ResponseEntity.ok(Map.of("d", 3,
                        "r", mensajeErrorImportacion(), "f", ""));
            }

            List<Registro> registros = obtenerExcel(excelArray);
            if (registros.isEmpty()) {
                return ResponseEntity.ok(Map.of("d", 3,
                        "r", mensajeSinFilasValidas(), "f", ""));
            }
            int duplicados = contarDuplicados(excelArray);
            if (duplicados > 0) {
                return ResponseEntity.ok(Map.of("d", false,
                        "r", mensajes.getMessage("MTTV Entrada Ventas", "Duplicados",
                                List.of(), List.of(), registros.size(), duplicados),
                        "f", ""));
            }

            String model = user.getModel();
            if (model == null || model.isBlank()) {
                throw new IllegalStateException("El modelo de ICM del usuario no esta configurado");
            }
            if ("DEBUG".equals(model)) {
                model = "femcoepdev";
            }

            String catStore = mttvService.catalogosAsJson("CatStore", List.of("IDStore"), model);
            String catPlaza = mttvService.catalogosAsJson("CatPlaza", List.of("IDPlaza", "IDStatus"), model);
            String registrosJson = mttvService.registrosAsJson(registros);
            List<Map<String, Object>> success = mttvService.ejecutarProceso(
                    registrosJson, catStore, catPlaza);

            String filePath = null;
            if (success.isEmpty()) {
                sendSftp();
            } else if (success.size() < registros.size()) {
                Object[][] reporte = convertirReporte(success);
                filePath = fileService.buildXlsx(reporte, NOMBRE_CARGA);
                sendSftp();
            }

            Map<String, Object> response = new LinkedHashMap<>();
            if (registros.size() > 0 && success.size() == registros.size()) {
                response.put("d", 3);
                response.put("r", mensajeSinInformacionValida());
            } else if (success.isEmpty()) {
                response.put("d", 1);
                response.put("r", mensajeCargaCompleta());
            } else {
                response.put("d", 2);
                response.put("r", mensajeCargaParcial());
            }
            response.put("f", filePath == null ? "" : filePath);
            return ResponseEntity.ok(response);
        } catch (IOException | SQLException | RuntimeException error) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "No se pudo procesar el archivo de MTTV Entrada Ventas", error);
        }
    }

    private List<Registro> obtenerExcel(Object[][] excelArray) {
        List<Registro> registros = new ArrayList<>();
        if (excelArray == null) {
            return registros;
        }
        for (int row = 1; row < excelArray.length; row++) {
            Object[] cells = excelArray[row];
            if (cells == null) {
                continue;
            }
            String idPlaza = texto(cells.length > 0 ? cells[0] : null).trim();
            String crTienda = texto(cells.length > 1 ? cells[1] : null).trim();
            if (idPlaza.isBlank() && crTienda.isBlank()) {
                continue;
            }
            if (cells.length < 5) {
                throw new IllegalArgumentException("La fila " + (row + 1)
                        + " debe tener cinco columnas: IDPLAZA, CRTIENDA, FECHA, TRAFICO y VTACONTABLE.");
            }

            LocalDate fecha = parseDate(texto(cells[2]));
            BigDecimal trafico = parseDecimal(texto(cells[3]), "TRAFICO", row + 1);
            BigDecimal ventaContable = parseDecimal(texto(cells[4]), "VTACONTABLE", row + 1);

            registros.add(new Registro(idPlaza, crTienda,
                    fecha.atStartOfDay().format(DateTimeFormatter.ofPattern("uuuu/MM/dd HH:mm:ss", Locale.ROOT)),
                    trafico, ventaContable));
        }
        return registros;
    }

    private int contarDuplicados(Object[][] excelArray) {
        java.util.Set<String> registrosUnicos = new java.util.LinkedHashSet<>();
        int duplicados = 0;
        if (excelArray == null) {
            return duplicados;
        }
        for (int row = 1; row < excelArray.length; row++) {
            Object[] cells = excelArray[row];
            if (cells == null) {
                continue;
            }
            String clave = texto(cells.length > 0 ? cells[0] : null).trim()
                    + "|" + texto(cells.length > 1 ? cells[1] : null).trim()
                    + "|" + texto(cells.length > 2 ? cells[2] : null).trim()
                    + "|" + texto(cells.length > 3 ? cells[3] : null).trim()
                    + "|" + texto(cells.length > 4 ? cells[4] : null).trim();
            if (!clave.replace("|", "").isBlank() && !registrosUnicos.add(clave)) {
                duplicados++;
            }
        }
        return duplicados;
    }

    private LocalDate parseDate(String fechaTexto) {
        if (fechaTexto == null || fechaTexto.isBlank()) {
            throw new IllegalArgumentException("El texto de la fecha no puede ser nulo o vacio.");
        }
        String[] formatos = {"dd/MM/uuuu", "dd-MM-uuuu", "uuuu/MM/dd", "uuuu-MM-dd"};
        for (String formato : formatos) {
            try {
                return LocalDate.parse(fechaTexto.trim(),
                        DateTimeFormatter.ofPattern(formato, Locale.ROOT));
            } catch (DateTimeParseException ignored) {
                // Intentar siguiente formato.
            }
        }
        throw new IllegalArgumentException("No se pudo convertir el texto '" + fechaTexto
                + "' a un valor de fecha valido.");
    }

    private BigDecimal parseDecimal(String value, String column, int row) {
        try {
            String normalized = value.trim().replace("$", "").replace(" ", "");
            if (normalized.contains(",") && normalized.contains(".")) {
                normalized = normalized.replace(".", "").replace(',', '.');
            } else {
                normalized = normalized.replace(',', '.');
            }
            return new BigDecimal(normalized);
        } catch (RuntimeException error) {
            throw new IllegalArgumentException("Valor numerico invalido en " + column
                    + " de la fila " + row + ": " + value, error);
        }
    }

    private Object[][] convertirReporte(List<Map<String, Object>> success) {
        if (success.isEmpty()) {
            return new Object[0][];
        }
        List<String> headers = new ArrayList<>(success.getFirst().keySet());
        Object[][] reporte = new Object[success.size() + 1][];
        reporte[0] = headers.toArray();
        for (int row = 0; row < success.size(); row++) {
            Map<String, Object> source = success.get(row);
            Object[] values = new Object[headers.size()];
            for (int column = 0; column < headers.size(); column++) {
                values[column] = source.get(headers.get(column));
            }
            reporte[row + 1] = values;
        }
        return reporte;
    }

    private void sendSftp() throws SQLException {
        EnvioPGPClass envio = envios.getObject();
        envio.setPantalla(EnvioPGPClass.enuPantalla.EntradaVentas);
        envio.enviar();
    }

    private String mensajeCargaCompleta() {
        return mensajes.tableBuilder("<tr><td>Ejecucion Completada Exitosamente</td><td>Se ejecuto correctamente el proceso externo "
                + "<br><strong>Carga de " + NOMBRE_CARGA + "</strong></td></tr>", 3);
    }

    private String mensajeCargaParcial() {
        return mensajes.tableBuilder("<tr><td>Ejecucion Completada Parcialmente</td><td>Se ejecuto parcialmente el proceso externo "
                + "<br><strong>Carga de " + NOMBRE_CARGA
                + ", por favor revise el archivo descargado para validar errores</strong></td></tr>", 3);
    }

    private String mensajeSinInformacionValida() {
        return mensajes.tableBuilder("<tr><td>Error al ejecutar el proceso de importacion del archivo de "
                + NOMBRE_CARGA + "</td><td>No se encontro informacion valida para importar "
                + "<br>Por favor verifique la informacion del archivo</td></tr>", 1);
    }

    private String mensajeSinFilasValidas() {
        return mensajes.tableBuilder("<tr><td>Problema</td><td>No hay filas validas para insertar.</td></tr>", 1);
    }

    private String mensajeErrorImportacion() {
        return mensajes.tableBuilder("<tr><td>Problema</td><td>No se encontraron datos para insertar.</td></tr>", 1);
    }

    private String texto(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private String limpiarTexto(String value) {
        return value == null ? "" : value.trim();
    }

    private User usuarioSesion(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object user = session == null ? null : session.getAttribute("User");
        return user instanceof User current ? current : null;
    }
}

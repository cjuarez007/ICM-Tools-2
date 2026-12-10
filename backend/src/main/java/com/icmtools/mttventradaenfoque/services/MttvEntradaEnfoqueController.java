package com.icmtools.mttventradaenfoque.services;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.icmtools.backend.appcode.Log;
import com.icmtools.backend.appcode.User;
import com.icmtools.backend.customservice.EnvioPGPClass;
import com.icmtools.backend.customservice.FileClass;
import com.icmtools.files.application.dto.CheckFileRequest;
import com.icmtools.files.application.services.FileService;
import com.icmtools.files.application.services.FileService.FileTemplate;
import org.springframework.context.annotation.Bean;
import com.icmtools.enfoque.services.EnfoqueService;
import com.icmtools.integrations.application.services.IcmTableService;
import com.icmtools.mttventradaenfoque.dto.RegistroMttvEntradaEnfoque;
import com.icmtools.shared.services.SharedController;
import com.icmtools.shared.plantillacorreo.application.services.EnvioCorreoService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.SessionAttribute;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/mttventradaenfoque")
public class MttvEntradaEnfoqueController {
    private static final String MODULO = "MTTVEntradaEnfoque";

    @Bean
    public static FileTemplate plantillaMttvEntradaEnfoque() {
        return new FileTemplate(MODULO, FileTemplate.Access.MANAGED) {
            @Override
            public boolean ignoreTrailingEmptyColumns() {
                return true;
            }

            @Override
            public boolean validateCells() {
                return false; // El modulo valida sus campos despues del encabezado.
            }

            @Override
            public DateTimeFormatter excelDateFormat(int column, short excelFormat) {
                return DateTimeFormatter.ISO_LOCAL_DATE;
            }
        };
    }

    private static final String PANTALLA = "MultiTienda Variable Entrada Enfoque";
    private static final int PLANTILLA_CONFIRMACION = 12;
    private static final List<String> COLUMNAS = List.of("TDA", "ENFOQ", "BEGDA", "ENDDA");
    private static final List<DateTimeFormatter> FORMATOS = List.of(
            "dd/MM/uuuu", "uuuu/MM/dd", "uuuu-MM-dd", "dd-MM-uuuu").stream()
            .map(p -> DateTimeFormatter.ofPattern(p, Locale.ROOT).withResolverStyle(ResolverStyle.STRICT)).toList();
    private static final Logger LOGGER = LoggerFactory.getLogger(MttvEntradaEnfoqueController.class);
    private final FileClass archivos;
    private final FileService files;
    private final Path carpeta;
    private final IcmTableService icm;
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final SharedController mensajes;
    private final EnvioCorreoService correo;
    private final Log log;
    private final String correoAdicional;
    private final String modelo;
    private final ObjectProvider<EnvioPGPClass> envios;

    public MttvEntradaEnfoqueController(FileClass archivos, FileService files,
            IcmTableService icm, JdbcTemplate jdbc, ObjectMapper mapper,
            SharedController mensajes, ObjectProvider<EnvioPGPClass> envios, EnvioCorreoService correo, Log log,
            @Value("${icmtools.mail.to:}") String correoAdicional,
            @Value("${icm.femcoep}") String modelo,
            @Value("${app.uploaded-files-dir:./data/UploadedFiles}") String raiz) {
        this.archivos = archivos;
        this.files = files;
        this.icm = icm;
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.mensajes = mensajes;
        this.correo = correo;
        this.log = log;
        this.correoAdicional = correoAdicional;
        this.modelo = modelo;
        this.envios = envios;
        this.carpeta = Path.of(raiz).resolve(MODULO);
    }

    private void verificarSesion(User usuario) {
        if (usuario == null || usuario.getEmail() == null || usuario.getEmail().isBlank()
                || !usuario.getEmail().equals(archivos.getSafeFileName(usuario.getEmail()))
                || usuario.getEmail().contains("/") || usuario.getEmail().contains("\\")
                || usuario.getModel() == null || usuario.getModel().isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Se requiere una sesión con correo y modelo.");
        }
    }

    @PostMapping(value = "/uploadfile", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadFile(@RequestParam("file") MultipartFile file,
            @SessionAttribute(value = "User", required = false) User usuario) throws IOException {
        verificarSesion(usuario);
        if (file.getOriginalFilename() == null || file.getOriginalFilename().isBlank()) {
            return Map.of("d", false, "m", "No se recibió ningún archivo.");
        }
        if (file.getSize() > 100L * 1024 * 1024) {
            return Map.of("d", false, "m", "El archivo supera el límite de 100 MB.");
        }
        String nombre = file.getOriginalFilename().toLowerCase(Locale.ROOT);
        if (!nombre.endsWith(".csv") && !nombre.endsWith(".xlsx")) {
            return Map.of("d", false, "m", "Tipo de archivo inválido (Solo .xlsx y .csv).");
        }
        if (file.isEmpty()) {
            return EnfoqueService.resultadoValidacion(EnfoqueService.ERROR_ARCHIVO_VACIO);
        }
        archivos.saveUploadedFile(file, carpeta.toString(), usuario.getEmail());
        return Map.of("d", true);
    }

    private Object[][] leerArchivo(CheckFileRequest solicitud, User usuario) throws IOException {
        verificarSesion(usuario);
        if (!MODULO.equals(solicitud.fileType()) || !(".xlsx".equals(solicitud.extension())
                || ".csv".equals(solicitud.extension()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Módulo o extensión incorrectos.");
        }
        Object[][] filas = files.getExcelArray(MODULO, solicitud.extension(), usuario.getEmail(), false);
        return EnfoqueService.normalizarCabeceraCsv(filas, solicitud.extension());
    }

    @PostMapping("/validate")
    public Map<String, Object> validar(@RequestBody CheckFileRequest solicitud,
            @SessionAttribute(value = "User", required = false) User usuario) throws IOException {
        Object[][] filas = leerArchivo(solicitud, usuario);
        String error = EnfoqueService.errorPlantilla(files, filas, COLUMNAS, false);
        return EnfoqueService.resultadoValidacion(error.isEmpty() ? EnfoqueService.camposFaltantes(filas, COLUMNAS) : error);
    }

    @PostMapping(value = "/insertdata", consumes = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, Object> insertar(@RequestBody CheckFileRequest solicitud,
            @SessionAttribute(value = "User", required = false) User usuario) throws IOException, SQLException {
        Object[][] filas = leerArchivo(solicitud, usuario);
        ResultadoLectura lectura = leerRegistros(filas);
        List<RegistroMttvEntradaEnfoque> registros = lectura.validos();
        int total = registros.size() + lectura.invalidos().size();
        if (total == 0) {
            return Map.of("d", 3, "r", mensajes.getMessage(PANTALLA, "ArchivoSinDatosValidos"));
        }
        var invalidos = new ArrayList<>(lectura.invalidos());
        if (!registros.isEmpty()) {
            invalidos.addAll(registrar(registros));
        }
        String reporte = invalidos.isEmpty() ? "" : files.buildXlsx(invalidos, "MultiTiendaVariable_EntradaEnfoque");
        int codigo = invalidos.isEmpty() ? 1 : invalidos.size() < total ? 2 : 3;
        if (codigo != 3) {
            enviarConfirmacion(usuario.getEmail(), registros);
            var envio = envios.getObject();
            envio.setPantalla(EnvioPGPClass.enuPantalla.EntradaEnfoque);
            envio.enviar();
        }
        String tipo = codigo == 1 ? "CargaCompleta" : codigo == 2 ? "CargaParcial" : "ArchivoSinDatosValidos";
        String mensaje = mensajes.getMessage(PANTALLA, tipo);
        return Map.of("d", codigo, "f", reporte, "r", mensaje);
    }

    private record ResultadoLectura(
            List<RegistroMttvEntradaEnfoque> validos,
            List<Map<String, Object>> invalidos) {}

    private ResultadoLectura leerRegistros(Object[][] filas) {
        if (filas == null || filas.length == 0 || filas[0].length != COLUMNAS.size()) {
            throw new IllegalArgumentException("Se requieren las columnas TDA, ENFOQ, BEGDA y ENDDA.");
        }
        for (int c = 0; c < COLUMNAS.size(); c++) {
            if (!COLUMNAS.get(c).equalsIgnoreCase(Objects.toString(filas[0][c], "").trim())) {
                throw new IllegalArgumentException("Se esperaba la columna " + COLUMNAS.get(c) + ".");
            }
        }
        var registros = new ArrayList<RegistroMttvEntradaEnfoque>();
        var invalidos = new ArrayList<Map<String, Object>>();
        for (int i = 1; i < filas.length; i++) {
            var valores = Arrays.stream(filas[i]).map(v -> Objects.toString(v, "").trim()).toList();
            if (valores.stream().allMatch(String::isEmpty)) continue;
            if (valores.size() != COLUMNAS.size()) {
                invalidos.add(filaInvalida(valores, i + 1));
                continue;
            }

            boolean incompleto = valores.stream().anyMatch(String::isEmpty);
            String inicio = null;
            String fin = null;
            try {
                inicio = incompleto ? null : fecha(valores.get(2), i + 1, "BEGDA");
                fin = incompleto ? null : fecha(valores.get(3), i + 1, "ENDDA");
            } catch (IllegalArgumentException ignored) {
                invalidos.add(filaInvalida(valores, i + 1));
                continue;
            }
            if (incompleto) {
                invalidos.add(filaInvalida(valores, i + 1));
                continue;
            }
            registros.add(new RegistroMttvEntradaEnfoque(valores.get(0), valores.get(1), inicio, fin));
        }
        return new ResultadoLectura(registros, invalidos);
    }

    private Map<String, Object> filaInvalida(List<String> valores, int fila) {
        Map<String, Object> filaReporte = new LinkedHashMap<>();
        for (int c = 0; c < COLUMNAS.size(); c++) {
            filaReporte.put(COLUMNAS.get(c), c < valores.size() ? valores.get(c) : "");
        }
        filaReporte.put("Fila", fila);
        return filaReporte;
    }

    private String fecha(String valor, int fila, String columna) {
        for (var formato : FORMATOS) {
            try {
                return LocalDate.parse(valor, formato).atStartOfDay().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
            } catch (DateTimeParseException ignored) {
                // Intentar el siguiente formato admitido.
            }
        }
        throw new IllegalArgumentException("Fecha inválida en " + columna + ", fila " + fila + ".");
    }

    private List<Map<String, Object>> registrar(List<RegistroMttvEntradaEnfoque> registros)
            throws JsonProcessingException {
        String catalogo = icm.getTableAsJson("CatStore", List.of("IDStore"), modelo);
        return jdbc.queryForList("SELECT * FROM public.z_mt_inc_variable_entrada_enfoque(?::json, ?::json)",
                mapper.writeValueAsString(registros), catalogo);
    }

    private void enviarConfirmacion(String email, List<RegistroMttvEntradaEnfoque> registros) {
        try {
            String destinos = correoAdicional.isBlank() ? email : email + ";" + correoAdicional;
            correo.Enviar(PLANTILLA_CONFIRMACION, destinos, null, generarReporteEnviados(registros), null,
                    modelo, PANTALLA);
        } catch (IOException | RuntimeException ex) {
            LOGGER.warn("No se pudo enviar el correo de confirmación de {}", PANTALLA, ex);
            try {
                log.insertApplicationLog(PANTALLA, "EnvioCorreo", "Error",
                        "No se pudo enviar el correo de confirmación: " + ex.getMessage());
            } catch (SQLException | RuntimeException logError) {
                LOGGER.error("No se pudo registrar el fallo del correo de confirmación", logError);
            }
        }
    }

    private String generarReporteEnviados(List<RegistroMttvEntradaEnfoque> registros) throws IOException {
        var filas = registros.stream().map(registro -> {
            Map<String, Object> fila = new LinkedHashMap<>();
            fila.put("TDA", registro.tienda());
            fila.put("ENFOQ", registro.enfoque());
            fila.put("BEGDA", registro.inicio());
            fila.put("ENDDA", registro.fin());
            return fila;
        }).toList();
        return files.buildXlsx(filas, "MTTVEntradaEnfoque_Enviados");
    }
}

package com.icmtools.mttventradaenfoque.application.service;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.icmtools.backend.appcode.Log;
import com.icmtools.backend.appcode.User;
import com.icmtools.backend.customservice.EnvioPGPClass;
import com.icmtools.backend.customservice.FileClass;
import com.icmtools.files.application.dto.CheckFileRequest;
import com.icmtools.files.application.services.FileService;
import com.icmtools.mttventradaenfoque.dto.RegistroMttvEntradaEnfoque;
import com.icmtools.mttventradaenfoque.services.MttvEntradaEnfoqueService;
import com.icmtools.shared.services.SharedController;
import com.icmtools.shared.plantillacorreo.application.services.EnvioCorreoService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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
    private static final String PANTALLA = "MultiTienda Variable Entrada Enfoque";
    private static final int PLANTILLA_CONFIRMACION = 12;
    private static final Logger LOGGER = LoggerFactory.getLogger(MttvEntradaEnfoqueController.class);
    private final FileClass archivos;
    private final FileService files;
    private final Path carpeta;
    private final MttvEntradaEnfoqueService servicio;
    private final SharedController mensajes;
    private final EnvioCorreoService correo;
    private final Log log;
    private final String correoAdicional;
    private final ObjectProvider<EnvioPGPClass> envios;

    public MttvEntradaEnfoqueController(FileClass archivos, FileService files, MttvEntradaEnfoqueService servicio,
            SharedController mensajes, ObjectProvider<EnvioPGPClass> envios, EnvioCorreoService correo, Log log,
            @Value("${icmtools.mail.to:}") String correoAdicional,
            @Value("${app.uploaded-files-dir:./data/UploadedFiles}") String raiz) {
        this.archivos = archivos;
        this.files = files;
        this.servicio = servicio;
        this.mensajes = mensajes;
        this.correo = correo;
        this.log = log;
        this.correoAdicional = correoAdicional;
        this.envios = envios;
        this.carpeta = Path.of(raiz).resolve(MODULO);
    }

    private void verificarSesion(User usuario) {
        if (usuario == null || usuario.getEmail() == null || usuario.getEmail().isBlank()
                || usuario.getModel() == null || usuario.getModel().isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Se requiere una sesión con correo y modelo.");
        }
    }

    @PostMapping(value = "/uploadfile", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadFile(@RequestParam("file") MultipartFile file,
            @SessionAttribute(value = "User", required = false) User usuario) throws IOException {
        verificarSesion(usuario);
        if (file.isEmpty() || file.getOriginalFilename() == null) {
            return Map.of("d", false, "m", "No se recibió ningún archivo.");
        }
        if (file.getSize() > 100L * 1024 * 1024) {
            return Map.of("d", false, "m", "El archivo supera el límite de 100 MB.");
        }
        String nombre = file.getOriginalFilename().toLowerCase(Locale.ROOT);
        if (!nombre.endsWith(".csv") && !nombre.endsWith(".xlsx")) {
            return Map.of("d", false, "m", "Tipo de archivo inválido (Solo .xlsx y .csv).");
        }
        archivos.saveUploadedFile(file, carpeta.toString(), usuario.getEmail());
        return Map.of("d", true);
    }

    @PostMapping(value = "/insertdata", consumes = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, Object> insertar(@RequestBody CheckFileRequest solicitud,
            @SessionAttribute(value = "User", required = false) User usuario) throws IOException, SQLException {
        verificarSesion(usuario);
        if (!MODULO.equals(solicitud.fileType()) || !(".xlsx".equals(solicitud.extension())
                || ".csv".equals(solicitud.extension()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Módulo o extensión incorrectos.");
        }
        Object[][] filas = files.getExcelArray(MODULO, solicitud.extension(), usuario.getEmail(), false);
        List<RegistroMttvEntradaEnfoque> registros;
        try {
            registros = servicio.leerRegistros(filas);
        } catch (IllegalArgumentException ex) {
            return Map.of("d", 3, "r", ex.getMessage());
        }
        int total = registros.size();
        if (total == 0) {
            return Map.of("d", 3, "r", mensajes.getMessage(PANTALLA, "SinImportacion"));
        }
        var invalidos = servicio.registrar(registros, usuario.getModel());
        String reporte = invalidos.isEmpty() ? "" : files.buildXlsx(invalidos, "MultiTiendaVariable_EntradaEnfoque");
        int codigo = invalidos.isEmpty() ? 1 : invalidos.size() < total ? 2 : 3;
        if (codigo != 3) {
            enviarConfirmacion(usuario.getEmail(), registros);
            var envio = envios.getObject();
            envio.setPantalla(EnvioPGPClass.enuPantalla.EntradaEnfoque);
            envio.enviar();
        }
        String tipo = codigo == 1 ? "CargaCompleta" : codigo == 2 ? "CargaParcial" : "SinImportacion";
        return Map.of("d", codigo, "f", reporte, "r", mensajes.getMessage(PANTALLA, tipo, total, invalidos.size()));
    }

    private void enviarConfirmacion(String email, List<RegistroMttvEntradaEnfoque> registros) {
        try {
            String destinos = correoAdicional.isBlank() ? email : email + ";" + correoAdicional;
            correo.Enviar(PLANTILLA_CONFIRMACION, destinos, null, generarReporteEnviados(registros), null,
                    "femcoepprd", PANTALLA);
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

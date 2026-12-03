package com.icmtools.mttventradaenfoque;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.icmtools.backend.appcode.User;
import com.icmtools.backend.appcode.Log;
import com.icmtools.backend.customservice.EnvioPGPClass;
import com.icmtools.backend.customservice.FileClass;
import com.icmtools.files.application.dto.CheckFileRequest;
import com.icmtools.files.application.dto.ValidateFileRequest;
import com.icmtools.files.application.services.FileService;
import com.icmtools.integrations.application.services.IcmTableService;
import com.icmtools.mttventradaenfoque.application.service.MttvEntradaEnfoqueController;
import com.icmtools.mttventradaenfoque.services.MttvEntradaEnfoqueService;
import com.icmtools.shared.services.SharedController;
import com.icmtools.shared.plantillacorreo.application.services.EnvioCorreoService;
import com.icmtools.shared.plantillacorreo.application.services.CorreoAttachmentFactory;
import com.icmtools.shared.plantillacorreo.application.services.PlantillaCorreoService;
import com.icmtools.shared.plantillacorreo.domain.entities.PlantillaCorreo;
import com.icmtools.integrations.application.dto.IcmEmailRequestDto;
import com.icmtools.integrations.infrastructure.clients.RestIcmClient;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@ExtendWith(MockitoExtension.class)
class MttvEntradaEnfoqueTest {
    @TempDir Path root;
    @Mock JdbcTemplate jdbc;
    @Mock IcmTableService icm;
    @Mock ObjectProvider<EnvioPGPClass> envios;
    @Mock EnvioCorreoService correo;
    @Mock Log log;
    private final ObjectMapper mapper = new ObjectMapper();
    private final FileClass archivos = new FileClass();
    private static final String MODULO = "MTTVEntradaEnfoque";

    @Test
    void validaPlantillaDistribuidaSinContarCeldasConSoloFormato() throws Exception {
        var files = new FileService(archivos, root.toString());
        var usuario = usuario();
        var http = new MockHttpServletRequest();
        http.getSession().setAttribute("User", usuario);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(http));
        try {
            var modulo = Files.createDirectory(root.resolve(MODULO));
            Files.copy(Path.of("..", "frontend", "src", "app", "TemplateFiles",
                    "ICMToolsPlantilla_MTTVEntradaEnfoque.xlsx"), modulo.resolve("otro.xlsx"));
            assertEquals(false, files.checkExists(new CheckFileRequest(MODULO, ".xlsx")).get("d"));
            Files.move(modulo.resolve("otro.xlsx"), modulo.resolve(usuario.getEmail() + ".xlsx"));
            var validacion = new ValidateFileRequest(MODULO, ".xlsx", new String[]{"TDA", "ENFOQ", "BEGDA", "ENDDA"},
                    new String[]{"String", "String", "Date", "Date"}, null, null, null, null, false);
            assertEquals(true, files.validate(validacion).get("d"));
            var servicio = new MttvEntradaEnfoqueService(icm, jdbc, mapper);
            var filas = servicio.leerRegistros(files.getExcelArray(MODULO, ".xlsx", usuario.getEmail(), false));
            assertEquals("2025-10-01T00:00:00", filas.getFirst().inicio());
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }
    }

    @ParameterizedTest
    @CsvSource({"0,1,false", "1,2,false", "2,3,false", "1,2,true"})
    void importaConCatalogoDelModeloYEnviaSoloSiHayAceptados(int rechazados, int codigo, boolean fallaCorreo) throws Exception {
        var files = new FileService(archivos, root.toString());
        var servicio = new MttvEntradaEnfoqueService(icm, jdbc, mapper);
        var controller = new MttvEntradaEnfoqueController(archivos, files, servicio, new SharedController(),
                envios, correo, log, "adicional@example.com", root.toString());
        var usuario = usuario();
        String csv = "TDA,ENFOQ,BEGDA,ENDDA\n001,D,01/10/2025,2025/10/31\n002,E,01/10/2025,2025/10/31";
        controller.uploadFile(new MockMultipartFile("file", "entrada.csv", "text/csv",
                csv.getBytes(StandardCharsets.UTF_8)), usuario);
        String catalogo = "[{\"IDStore\":\"001\"}]";
        when(icm.getTableAsJson("CatStore", List.of("IDStore"), "modeloPrueba")).thenReturn(catalogo);
        var json = ArgumentCaptor.forClass(String.class);
        var errores = List.<Map<String, Object>>of(Map.of("Error", "Uno"), Map.of("Error", "Dos"));
        when(jdbc.queryForList(eq("SELECT * FROM public.z_mt_inc_variable_entrada_enfoque(?::json, ?::json)"),
                json.capture(), eq(catalogo))).thenReturn(errores.subList(0, rechazados));
        var envio = mock(EnvioPGPClass.class);
        if (rechazados < 2) when(envios.getObject()).thenReturn(envio);
        if (fallaCorreo) {
            doThrow(new IllegalStateException("Correo no disponible")).when(correo)
                    .Enviar(eq(12), anyString(), isNull(), anyString(), isNull(), eq("femcoepprd"),
                            eq("MultiTienda Variable Entrada Enfoque"));
        }

        var respuesta = controller.insertar(new CheckFileRequest(MODULO, ".csv"), usuario);
        assertEquals(codigo, respuesta.get("d"));
        assertEquals(mapper.readTree("""
                {"IDStore":"001","Enfoque":"D","BEGDA":"2025-10-01T00:00:00","ENDDA":"2025-10-31T00:00:00"}
                """), mapper.readTree(json.getValue()).get(0));
        if (rechazados > 0) assertTrue(Files.isRegularFile(Path.of((String) respuesta.get("f"))));
        else assertEquals("", respuesta.get("f"));
        if (rechazados < 2) {
            var adjunto = ArgumentCaptor.forClass(String.class);
            verify(correo).Enviar(eq(12), eq("usuario@example.com;adicional@example.com"), isNull(),
                    adjunto.capture(), isNull(), eq("femcoepprd"), eq("MultiTienda Variable Entrada Enfoque"));
            assertNotEquals(respuesta.get("f"), adjunto.getValue());
            try (var libro = WorkbookFactory.create(Path.of(adjunto.getValue()).toFile())) {
                var hoja = libro.getSheetAt(0);
                assertEquals(2, hoja.getLastRowNum());
                assertEquals(List.of("TDA", "ENFOQ", "BEGDA", "ENDDA"),
                        java.util.stream.IntStream.range(0, 4)
                                .mapToObj(c -> hoja.getRow(0).getCell(c).getStringCellValue()).toList());
                assertEquals("001", hoja.getRow(1).getCell(0).getStringCellValue());
            }
            if (fallaCorreo) {
                verify(log).insertApplicationLog(eq("MultiTienda Variable Entrada Enfoque"), eq("EnvioCorreo"),
                        eq("Error"), contains("Correo no disponible"));
            }
            verify(envio).setPantalla(EnvioPGPClass.enuPantalla.EntradaEnfoque);
            verify(envio).enviar();
        } else {
            verifyNoInteractions(envios, correo);
        }
    }

    @Test
    void personalizaSoloElAsuntoDeEsteEnvioSinModificarLaPlantillaCompartida() {
        var plantillas = mock(PlantillaCorreoService.class);
        var cliente = mock(RestIcmClient.class);
        var envio = new EnvioCorreoService(plantillas, new CorreoAttachmentFactory(), cliente);
        var plantilla = new PlantillaCorreo();
        plantilla.setAsunto("Enfoque");
        plantilla.setMensaje("Detalle de la carga");
        plantilla.setDestinatarios("usuario@example.com");
        plantilla.setCc("");
        when(plantillas.getById(12)).thenReturn(java.util.Optional.of(plantilla));

        envio.Enviar(12, null, null, null, null, "modelo", "MultiTienda Variable Entrada Enfoque");
        envio.Enviar(12, "modelo");

        var payload = ArgumentCaptor.forClass(IcmEmailRequestDto.class);
        verify(cliente, times(2)).sendMail(payload.capture(), eq("modelo"));
        var correos = payload.getAllValues();
        assertEquals("MultiTienda Variable Entrada Enfoque", correos.getFirst().subject());
        assertEquals("Enfoque", correos.getLast().subject());
        assertEquals("Detalle de la carga", correos.getFirst().body());
    }

    private User usuario() {
        var usuario = new User();
        usuario.setEmail("usuario@example.com");
        usuario.setModel("modeloPrueba");
        return usuario;
    }
}

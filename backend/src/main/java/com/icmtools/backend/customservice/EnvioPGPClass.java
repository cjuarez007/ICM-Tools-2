package com.icmtools.backend.customservice;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import javax.sql.DataSource;

import com.icmtools.backend.appcode.User;
import com.icmtools.backend.config.PostgresConnectionFactory;
import com.icmtools.backend.pgptosftp.PgpSftpService;
import jakarta.servlet.http.HttpSession;
import org.bouncycastle.openpgp.PGPException;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Service
@Lazy
@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
public class EnvioPGPClass {

    /**
     * Modelo utilizado para el envio.
     */
    private String modelo = "";

    /**
     * Fuente de datos PostgreSQL creada con la configuracion de la aplicacion.
     */
    private final DataSource dataSource;

    private final PgpSftpService pgpSftpService;

    /**
     * Cantidad de registros enviados.
     */
    private int registros = 0;

    /**
     * Usuario asociado al envio.
     */
    private String usuario = "";

    /**
     * Nombre del archivo.
     */
    private String archivo;

    /**
     * Consulta SQL que enviara la informacion PGP.
     */
    private String consultaSql;

    /**
     * Modelo que se usara por omision.
     */
    private String modeloOmision;

    /**
     * Pantalla asociada al envio.
     */
    private enuPantalla pantalla = enuPantalla.Ninguna;

    /**
     * Crea el servicio usando la configuracion PostgreSQL de la aplicacion.
     *
     * @param connectionFactory fabrica de conexiones PostgreSQL
     * @param pgpSftpService servicio de cifrado y envio
     */
    public EnvioPGPClass(PostgresConnectionFactory connectionFactory, PgpSftpService pgpSftpService) {
        this.dataSource = connectionFactory.createDataSource();
        this.pgpSftpService = pgpSftpService;
    }

    /**
     * Enumeracion de pantallas disponibles.
     */
    public enum enuPantalla {
        Ninguna(-1),
        Prueba(0),
        Enfoque(1),
        Excepciones(2),
        Tiendas(3),
        TiendasExcepciones(99),
        TiendasGanadoras(5),
        PagosManuales(7),
        Entrada(8),
        EntradaEnfoque(9),
        EntradaVentas(10),
        MultiTiendaFijoEntrada(11),
        EmpleadosActivos(12),
        MontoDistribuible(14),
        PorcentajeVenta(15),
        VentaMonto(16),
        VentaUnidades(17),
        ConfiguracionDistribuciones(22),
        ConfiguracionPorcentajeVenta(23),
        BonosTransporte(25),
        HistoricoEmpleadosActivos(26),
        Metas(27),
        Ventas(28),
        EmpleadosLideres(30);

        private final int value;

        enuPantalla(int value) {
            this.value = value;
        }

        public int getValue() {
            return value;
        }
    }

    /**
     * Regresa el nombre del archivo.
     *
     * @return nombre del archivo
     */
    public String getArchivo() {
        return archivo;
    }

    public void setArchivo(String archivo) {
        this.archivo = archivo;
    }

    /**
     * Regresa la consulta SQL.
     *
     * @return consulta SQL que enviara la informacion PGP
     */
    public String getConsultaSql() {
        return consultaSql;
    }

    public void setConsultaSql(String consultaSql) {
        this.consultaSql = consultaSql;
    }

    /**
     * Regresa el modelo por omision.
     *
     * @return modelo por omision
     */
    public String getModeloOmision() {
        return modeloOmision;
    }

    public void setModeloOmision(String modeloOmision) {
        this.modeloOmision = modeloOmision;
    }

    /**
     * Regresa la pantalla asociada al envio.
     *
     * @return enumeracion de la pantalla
     */
    public enuPantalla getPantalla() {
        return pantalla;
    }

    public void setPantalla(enuPantalla pantalla) {
        this.pantalla = pantalla;
    }

    /**
     * Envia el archivo correspondiente a la pantalla o a los parametros configurados
     * y registra el resultado. Requiere una instancia independiente por operacion.
     *
     * @throws IllegalArgumentException si faltan parametros requeridos
     * @throws SQLException si no se puede registrar el envio
     * @throws IllegalStateException si la sesion tiene un usuario incompatible o falla el envio
     */
    public void enviar() throws SQLException {
        cargarValores();
        validarParametrosRequeridos();

        usuario = "";
        modelo = "";
        registros = 0;
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        HttpSession session = attributes instanceof ServletRequestAttributes servletAttributes
                ? servletAttributes.getRequest().getSession(false) : null;
        Object sessionUser = session == null ? null : session.getAttribute("User");
        if (sessionUser != null && !(sessionUser instanceof User)) {
            throw new IllegalStateException("El atributo User de la sesion tiene un tipo incompatible");
        }

        String mensaje;
        if (sessionUser == null) {
            mensaje = "Usuario no autenticado o sesión expirada.";
        } else {
            User user = (User) sessionUser;
            usuario = user.getEmail();
            String userModel = user.getModel();
            modelo = userModel == null || userModel.isEmpty() || userModel.equals("DEBUG")
                    ? modeloOmision : userModel;
            mensaje = enviarArchivoPGP();
        }

        registrarEnvio(mensaje);
        if (!"OK".equals(mensaje) && !"Sin Registros".equals(mensaje)) {
            throw new IllegalStateException("El archivo PGP no pudo ser enviado");
        }
    }

    /**
     * Carga el archivo, la consulta y el modelo predeterminados de la pantalla.
     * Si no hay pantalla seleccionada, conserva los valores existentes.
     */
    private void cargarValores() {
        switch (pantalla) {
            case Prueba -> {
                archivo = "ICMTools-Prueba";
                consultaSql = "SELECT * FROM \"ICMToolsScreens\";";
                modeloOmision = "femcovsprd";
            }
            case Enfoque -> {
                archivo = "Clasificaciones";
                consultaSql = "SELECT * FROM DataObjetivesClasificaciones;";
                modeloOmision = "femcoepdev";
            }
            case Excepciones -> {
                archivo = "Excepciones";
                consultaSql = "SELECT * FROM \"Excepciones_PGP\"();";
                modeloOmision = "femcoepdev";
            }
            case Tiendas -> {
                archivo = "Tiendas";
                consultaSql = "SELECT idsociety, idpersonaldivision, idstore, startdate, enddate, amount FROM cfgstoretransportationaid;";
                modeloOmision = "femcoepdev";
            }
            case TiendasExcepciones -> {
                archivo = "ExepcionesDeTiendas";
                consultaSql = "SELECT idsociety, idpersonaldivision, idstore, payeeid, startdate, enddate, amount FROM cfgexceptiontransportationaid;";
                modeloOmision = "femcoepdev";
            }
            case TiendasGanadoras -> {
                archivo = "TiendasGanadoras";
                consultaSql = "SELECT \"Tienda\", \"Concurso\", \"ValDescripcion\", \"ValStatus\" FROM TiendasGanadorasConcurso WHERE \"ValStatus\" = '1'";
                modeloOmision = "femcoepdev";
            }
            case PagosManuales -> {
                archivo = "PagosManuales";
                consultaSql = "SELECT EmpleadoID, CentroTrabajoID, ComponenteID, Fecha, Monto, Comentarios, aprobado, fechaAprobacion, Aprobador, Insercion FROM FEMCO_DTPagosManuales;";
                modeloOmision = "femcodev";
            }
            case MultiTiendaFijoEntrada -> {
                archivo = "MultiTiendaFijo-Entrada";
                consultaSql = "SELECT CasoTabulador, CRPLAZA_A, CRTIENDA_A, TDA_A, CRPLAZA_B, CRTIENDA_B, TDA_B, BEGDA, ENDDA, LGART, IDS, DesError, DateInsert FROM VALIDACION_COMPLEJIDAD2;";
                modeloOmision = "femcoepdev";
            }
            case EmpleadosLideres -> {
                archivo = "EmpleadosLideres";
                consultaSql = "SELECT \"TiendaID\", \"EmpleadoID\", \"ConceptoEvaluadoID\", \"Fecha\", \"Calificacion\", \"CalificacionTexto\", \"Insercion\", \"CalificacionTextoID\", \"Usuario\" FROM \"FEMCO_dtOxxoTdaEvaluaciones\";";
                modeloOmision = "femcodev";
            }
            case Entrada -> {
                archivo = "MultiTiendaVariable-Entrada";
                consultaSql = "SELECT \"CASOTABULADOR\", \"CRPLAZA_A\", \"CRTIENDA_A\", \"TDA_A\", \"CRPLAZA_B\", \"CRTIENDA_B\", \"TDA_B\", \"BEGDA\", \"ENDDA\", \"LGART\", \"IDS\", \"DateInsert\" FROM \"FEMCOEPSAP_VALIDACION_VARIABLE\" WHERE \"IDS\" = 1;";
                modeloOmision = "femcoepdev";
            }
            case EntradaEnfoque -> {
                archivo = "MultiTiendaVariable-Enfoque";
                consultaSql = "SELECT \"TIENDA\", \"ENFOQUE\", \"BEGDA\", \"ENDDA\" FROM \"FEMCOEPSAP_ENFOQUE_TDA\";";
                modeloOmision = "femcoepdev";
            }
            case EntradaVentas -> {
                archivo = "MultiTiendaVariable-Ventas";
                consultaSql = "SELECT \"IDSTORE\", \"FECHA\", \"VTACONTABLE\", \"TRAFICO\", \"IDSTATUS\" FROM \"FEMCOEPSAP_VTA_TDA_MULTI_HISTORY\";";
                modeloOmision = "femcoepdev";
            }
            case MontoDistribuible -> {
                archivo = "Categoria-MontoDistribuible";
                consultaSql = "SELECT idsociety, idplaza, plaza, idstore, store, amount, taxamount, idwagetype FROM public.distributable_category_amount WHERE idstatus = 1;";
                modeloOmision = "femcovsdev";
            }
            case EmpleadosActivos -> {
                archivo = "Categoria-EmpleadosActivos";
                consultaSql = "SELECT \"IDSociety\", \"IDPlaza\", \"Plaza\", \"IDStore\", \"Store\", \"IDPayee\", \"IDPosition\" FROM \"FEMCOVS_ActiveEmployees_CI\" WHERE \"IDStatus\" = true;";
                modeloOmision = "femcovsdev";
            }
            case PorcentajeVenta -> {
                archivo = "Categoria-PorcentajeVenta";
                consultaSql = "SELECT \"categoriaId\", \"sociedadId\", \"plazaId\", \"distritoId\", \"tiendaId\", \"PorcentajeSociedad\", \"IDStatus\" FROM \"FEMCOVS_CfgPorcentajeVentaSociedad\" WHERE \"IDStatus\" = true;";
                modeloOmision = "femcovsdev";
            }
            case VentaMonto -> {
                archivo = "Categoria-VentaMonto";
                consultaSql = "SELECT \"IDSociety\", \"IDPlaza\", \"Plaza\", \"IDStore\", \"Store\", \"IDWageType\", \"SoldUnits\", \"IDStatus\", \"StatusDetail\"  FROM \"FEMCOVS_AmountCategorySales\" WHERE \"IDStatus\" = true;";
                modeloOmision = "femcovsdev";
            }
            case VentaUnidades -> {
                archivo = "Categoria-VentaUnidades";
                consultaSql = "SELECT idplaza, plaza, idstore, store, idpayee, idcashier, idwagetype, soldunits FROM femcovs_unitscategorysales WHERE idstatus = 1;";
                modeloOmision = "femcovsdev";
            }
            case ConfiguracionDistribuciones -> {
                archivo = "IncentivoCerveza-ConfiguracionDistribuciones";
                consultaSql = "SELECT * FROM configdistributiondetalles;";
                modeloOmision = "femcovsdev";
            }
            case ConfiguracionPorcentajeVenta -> {
                archivo = "IncentivoCerveza-ConfiguracionPorcentajeVentas";
                consultaSql = "SELECT idsociety, idplaza, iddistrict, idstore, value FROM public.femcovs_configsalespercentage WHERE idstatus = '1';";
                modeloOmision = "femcovsdev";
            }
            case HistoricoEmpleadosActivos -> {
                archivo = "IncentivoCerveza-HistoricoEmpleadosActivos";
                consultaSql = "SELECT id_society, id_plaza, id_store, payee_id, start_date, end_date, role FROM femcovs_hist_active_employees WHERE id_status = '1';";
                modeloOmision = "femcovsdev";
            }
            case Ventas -> {
                archivo = "VentaSugerida-Ventas";
                consultaSql = "SELECT * FROM suggestedsalesales WHERE idstatus = true;";
                modeloOmision = "femcovsdev";
            }
            case Metas -> {
                archivo = "VentaSugerida-ImportMetas";
                consultaSql = "SELECT IDPlaza, IDStore, DateStart, DateEnd, IDPromotionType, Target FROM suggestedsaletargets;";
                modeloOmision = "femcovsdev";
            }
            case BonosTransporte -> {
                archivo = "BonoTransporte";
                consultaSql = "SELECT * FROM public.\"BonoTransporteArchivoPGP\"();";
                modeloOmision = "femcoepdev";
            }
            case null -> {
                // Mantiene los valores establecidos por el llamador.
            }
            case Ninguna -> {
                // Mantiene los valores establecidos por el llamador.
            }
        }
    }

    /**
     * Comprueba que los parametros requeridos para el envio tengan valor.
     *
     * @throws IllegalArgumentException si algun parametro requerido esta vacio
     */
    private void validarParametrosRequeridos() {
        if (archivo == null || archivo.isBlank()) {
            throw new IllegalArgumentException("El nombre de archivo (Archivo) no puede ser vacío.");
        }

        if (consultaSql == null || consultaSql.isBlank()) {
            throw new IllegalArgumentException("La consulta SQL (ConsultaSql) no puede ser vacía.");
        }

        if (modeloOmision == null || modeloOmision.isBlank()) {
            throw new IllegalArgumentException("El modelo por omisión (ModeloOmision) no puede ser vacío.");
        }
    }

    /**
     * Registra en PostgreSQL el resultado del envio del archivo PGP.
     *
     * @param mensaje "OK" si el archivo fue enviado; de lo contrario, el mensaje de error
     * @throws SQLException si falla la conexion o la ejecucion del procedimiento
     */
    private void registrarEnvio(String mensaje) throws SQLException {
        boolean enviado = "OK".equals(mensaje);
        String sql = "CALL public.registrarenviopgp(?, ?, ?, ?, ?, ?)";
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setQueryTimeout(60 * 5);
            statement.setString(1, archivo);
            statement.setString(2, modelo);
            statement.setString(3, usuario);
            statement.setInt(4, registros);
            statement.setBoolean(5, enviado);
            statement.setString(6, mensaje);
            statement.execute();
        }
    }

    /**
     * Ejecuta la consulta configurada y envia sus resultados cifrados por PGP
     * mediante SFTP.
     *
     * @return "OK" si se envio el archivo; de lo contrario, el mensaje del error
     */
    private String enviarArchivoPGP() {
        String retorno = "OK";
        try {
            List<String> headers = new ArrayList<>();
            List<List<String>> rows = new ArrayList<>();
            String sql = consultaSql;
            try (Connection connection = dataSource.getConnection();
                    PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setQueryTimeout(60 * 30);
                try (ResultSet result = statement.executeQuery()) {
                    ResultSetMetaData metadata = result.getMetaData();
                    int columnCount = metadata.getColumnCount();
                    for (int column = 1; column <= columnCount; column++) {
                        headers.add(metadata.getColumnLabel(column));
                    }
                    while (result.next()) {
                        List<String> row = new ArrayList<>(columnCount);
                        for (int column = 1; column <= columnCount; column++) {
                            row.add(result.getString(column));
                        }
                        rows.add(row);
                    }
                }
            }

            registros = rows.size();
            if (registros > 0) {
                pgpSftpService.send(archivo, headers, rows, modelo);
            } else {
                retorno = "Sin Registros";
            }
        } catch (SQLException | IOException | PGPException | RuntimeException error) {
            String message = error.getMessage();
            retorno = message == null || message.isBlank() ? error.getClass().getSimpleName() : message;
            if ("OK".equals(retorno) || "Sin Registros".equals(retorno)) {
                retorno = error.getClass().getSimpleName() + ": " + retorno;
            }
        }
        return retorno;
    }
}

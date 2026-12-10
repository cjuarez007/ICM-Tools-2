# ICM Tools

Repositorio monorepo preparado para contener el frontend Angular y el backend.

## Estructura

```text
frontend/   Aplicación Angular
backend/    Backend REST (pendiente de crear)
share.txt   Referencia original de shared.js
```

## Ejecutar frontend

```powershell
cd frontend
npm.cmd install
npm.cmd start
```

## Compilar frontend

```powershell
cd frontend
npm.cmd run build
```


## Backend

El backend es una API REST desarrollada con **Java 21 y Spring Boot**,
utilizando Maven para la gestión de dependencias y compilación.

Su objetivo es centralizar las integraciones y funcionalidades que
consume el frontend, incluyendo la comunicación con ICM.

### Tecnologías

-   Java 21 
-   Spring Boot 4.1.2
-   Maven.
-   Spring Web (`RestClient`).
-   Jackson para serialización y deserialización JSON.

### Arquitectura

El proyecto utiliza una organización basada en funcionalidades
(*feature-based packaging*), separando las responsabilidades de cada
componente.

### Convencion para crear controladores (equipo e IAs)

Los controladores nuevos se organizan por funcionalidad directamente bajo
`backend/src/main/java/com/icmtools`. Para cada modulo, crea una carpeta con
nombre en minusculas y las subcarpetas `dto` y `services`:

```text
com/icmtools/
  tiendasganadoras/
    dto/
    services/
      TiendasGanadorasController.java
  login/
    dto/
    services/
      LoginController.java
```

- Coloca los controladores en `com.icmtools.<modulo>.services`, aunque tengan
  el sufijo `Controller`. Esta es la convencion acordada para estos modulos;
  no crees nuevos controladores en `com.icmtools.backend.api`.
- Coloca los DTO de solicitudes y respuestas propios del modulo en
  `com.icmtools.<modulo>.dto`. No es necesario crear DTO vacios para llenar
  esa carpeta. Git no registra carpetas vacias.
- El nombre del archivo debe coincidir con la clase publica y su declaracion
  `package` debe corresponder a la ubicacion.
- Usa `@RestController`, `@RequestMapping` e inyeccion por constructor para
  las dependencias administradas por Spring.
- La clase principal esta en `com.icmtools`, por lo que estos paquetes quedan
  incluidos en el escaneo de componentes de Spring Boot.

Ejemplo de ubicacion:
`backend/src/main/java/com/icmtools/mimodulo/services/MiModuloController.java`.

```java
package com.icmtools.mimodulo.services;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/mimodulo")
public class MiModuloController {

    @GetMapping("/estado")
    public String estado() {
        return "OK";
    }
}
```

El contexto `/api` ya esta definido en `server.servlet.context-path`; no lo
repitas en `@RequestMapping`. El ejemplo expone `/api/mimodulo/estado`.

Al mover un controlador existente, actualiza su `package` y todos los imports,
incluidos los de pruebas. Conserva sus rutas HTTP, anotaciones de perfil y
comportamiento salvo que el cambio se solicite expresamente. Ejecuta las
pruebas relacionadas para comprobar la reubicacion. Por ejemplo:

```powershell
cd backend
.\mvnw.cmd "-Dtest=TiendasGanadorasUploadTest,LoginControllerTest" test
```

### Requisitos

Antes de ejecutar el backend, asegúrate de contar con:

-   JDK 21.
-   Visual Studio Code.
-   Extensiones de Java para VS Code.
-   Spring Boot Extension Pack (recomendado).

El proyecto incluye Maven Wrapper, por lo que no es necesario instalar
Maven globalmente.

### Referencias de shared.js en el frontend

El código original de `shared.js` se conserva como referencia en `share.txt`.
En Angular, `SharedService` (`frontend/src/app/shared/shared.service.ts`)
ofrece algunas operaciones relacionadas:

- `loadSocieties()` consulta `/api/shared/societies` usando la sesión del
  usuario. `PanelCarga` carga este catálogo cuando no recibe opciones de
  sociedades y no está en modo `soloTodas`; muestra los errores de consulta
  en el selector.
- `checkFileExists(request)` consulta `/api/files/checkexists`.
- `validateExcel(request)` consulta `/api/files/validate`.
- `insertData(apiUrl)` envía un cuerpo vacío; todavía no permite enviar
  `FileType` y `Extension`.

#### Patrón para llamadas a APIs específicas de una pantalla

Las llamadas a endpoints propios de una funcionalidad deben vivir en un
servicio de esa pantalla, no directamente en su componente. Por ejemplo,
`TiendasGanadorasService`
(`frontend/src/app/main/pages/tiendas-ganadoras/tiendas-ganadoras.service.ts`)
encapsula los endpoints de acceso, carga de archivo e importación de Tiendas
Ganadoras.

- Inyecta `HttpClient` en el servicio y expón métodos con nombres de operación
  (`checkAccess`, `uploadFile`, `insertData`, `uploadData`) que devuelvan
  `Observable` con tipos de respuesta explícitos.
- Mantén en el servicio las rutas HTTP, los métodos y la construcción de
  cuerpos propios del endpoint, como `FormData`.
- Define el prefijo común de los endpoints una sola vez como una propiedad
  `private readonly baseUrl`. En Tiendas Ganadoras su valor es
  `'/api/tiendasganadoras'`; cada método agrega la ruta de su operación, por
  ejemplo, `` `${this.baseUrl}/access` ``.
- Declara el servicio en los `providers` del componente de pantalla para
  mantener la dependencia acotada a esa funcionalidad.
- Deja en el componente la coordinación del flujo y la presentación: estados
  de carga, mensajes, navegación y reacción a respuestas o errores.
- Para operaciones compartidas entre pantallas, reutiliza los servicios
  compartidos existentes; no dupliques sus endpoints en el servicio de página.
- Si un servicio compartido necesita iniciar una operación específica de la
  página, pásale un callback tipado. Por ejemplo,
  `InsertDataSuccessService` recibe `uploadData` en sus opciones para ejecutar
  la carga parcial a través de `TiendasGanadorasService`, sin conocer la ruta
  de ese endpoint.

`LoadingBar` (`frontend/src/app/shared/loading-bar/loading-bar.ts`) reemplaza
`setLoadingBar`: llama `setLoadingBar(status, loadingValue)` en la instancia
del componente para mostrar el texto, el ancho y el porcentaje accesible. El
valor debe estar entre 0 y 100. La barra permanece oculta hasta la primera
actualización; el flujo de importación de Tiendas Ganadoras la utiliza.

`FormStatusService` (`frontend/src/app/shared/form-status/form-status.service.ts`) coordina
`setFormStatus` y `setLoadingBar` para cada pantalla. Decláralo en los
`providers` del componente de pantalla para aislar su estado, y conecta sus
componentes mediante `setFormTarget` y `setProgressTarget`. En Tiendas
Ganadoras coordina `PanelCarga` y `LoadingBar` con los estados `newfile`,
`processing`, `error`, `fail`, `success` y `partial`. El soporte de formularios con múltiples
archivos y la variante original con múltiples `selectors` aún no están migrados.

`PanelCarga` puede mostrar su barra de progreso con `mostrarProgreso` y emite
`progresoDisponible` para conectarla con `FormStatusService`. Sus entradas
`accesoPermitido` y `mensajeAcceso` controlan la presentación del panel y del
mensaje de acceso; la verificación de permisos permanece en la pantalla.

`ExcelValidationService` (`frontend/src/app/shared/excel-validation/excel-validation.service.ts`)
implementa `validateExcelFile`: se provee junto a `FormStatusService` en cada
pantalla y devuelve un `Observable` que debe suscribirse. Actualiza el progreso,
envía los campos de validación y llama `onSuccess` solo si `d` es `true`.
Ante errores de validación publica el HTML en `formStatus.errorMessage()` y
puede llamar `activateTable`; el HTML debe mostrarse con `[innerHTML]` de
Angular, sin desactivar su sanitización. Los errores HTTP se muestran y se
propagan al suscriptor. Para `BonosTransporte`, la pantalla debe proporcionar
`resetBonosTransporte` para limpiar sus indicadores antes de la solicitud.
La validación se utiliza en la importación de Tiendas Ganadoras.

`FileCheckService` (`frontend/src/app/shared/file-check/file-check.service.ts`) coordina
`CheckFileExists`: provéelo por pantalla junto a `FormStatusService` y
`ExcelValidationService`, y suscríbete a `checkFileExists(config, callbacks)`.
Primero comprueba el archivo y solo si existe inicia su validación; el callback
`onSuccess` se ejecuta únicamente cuando ambas etapas tienen éxito. Las
respuestas negativas se emiten al suscriptor; los errores HTTP se propagan y
se presentan mediante `errorMessage` y `errorDetail`. El indicador compartido
de importación se limpia si falla la comprobación o la validación y permanece
activo tras validación exitosa hasta que termine el proceso de importación.
El botón de Tiendas Ganadoras inicia esta comprobación.

`FileDeleteService` (`frontend/src/app/shared/file-delete/file-delete.service.ts`) implementa
`DeleteFile`. Provéelo por pantalla junto a `FormStatusService` y suscríbete a
`deleteFile(path)`: envía la ruta a `/api/files/delete` y, si falla la solicitud
o el servidor devuelve `d: false`, muestra el error en el formulario y propaga
el fallo. Se utiliza para limpiar los archivos de la importación.

`FileDownloadService` (`frontend/src/app/shared/file-download/file-download.service.ts`)
implementa `downloadAndDeleteFile`. Provéelo por pantalla junto a
`FileDeleteService` y `FormStatusService`. El método devuelve una promesa:
descarga el archivo usando su nombre y después solicita eliminarlo usando la
ruta original. Si la descarga falla, no solicita la eliminación; los errores
se propagan al invocador y los errores de eliminación también se muestran en
el formulario. El flujo de Tiendas Ganadoras la utiliza para reportes.

`InsertDataCompletionService` (`frontend/src/app/shared/insert-data-completion/insert-data-completion.service.ts`)
implementa `InsertData_OnComplete`. Provéelo por pantalla junto a
`FileDeleteService` y `FormStatusService`, y suscríbete a
`insertDataOnComplete(requestData)` tanto si la solicitud de importación
termina con éxito como si falla. El backend obtiene el correo de la sesión y
elimina únicamente el archivo correspondiente al módulo y extensión, sin
exponer al frontend la ruta física del servidor. Los errores se muestran en el
formulario y se propagan. Tiendas Ganadoras ejecuta esta limpieza al finalizar
la solicitud de inserción, incluso si falla.

`InsertDataErrorService` (`frontend/src/app/shared/insert-data-error/insert-data-error.service.ts`)
implementa `ID_OnError`. Provéelo por pantalla junto a `FormStatusService` y
llama `idOnError()` desde el manejador de error de la solicitud de importación.
Limpia el indicador de importación, cambia el formulario y la barra al estado
de error, muestra el mensaje de comunicación y deja deshabilitado el botón
con la etiqueta `Reintentar`. El soporte de múltiples archivos y `selectors`
sigue pendiente.
`insertDataOnError(error)` implementa el delegador `InsertData_OnError` para un
solo archivo y llama a `idOnError()`; el error recibido no se utiliza, igual que
en la función original.

`InsertDataSuccessService` (`frontend/src/app/shared/insert-data-success/insert-data-success.service.ts`)
implementa `ID_OnSuccess`. Provéelo por pantalla con `FormStatusService`,
`FileDeleteService`, `FileDownloadService` e `InsertDataErrorService`.
`await idOnSuccess(response, options)` actualiza el estado y progreso,
publica el HTML de resultado en `message()` y maneja la descarga del reporte.
La pantalla debe mostrar `message()` con `[innerHTML]` de Angular en los
paneles de éxito o carga parcial; los errores se publican en
`formStatus.errorMessage()`. Los callbacks opcionales `activateSuccess` y
`activateTable` deben esperar a que Angular renderice el panel correspondiente
antes de localizar su tabla, y devolver una promesa si la activación es
asíncrona. `options` incluye `logPage` y el callback `uploadData`.
`insertDataOnSuccess(response, options)` implementa el delegador
`InsertData_OnSuccess` para un archivo y devuelve la promesa de `idOnSuccess`,
incluidos sus posibles errores.

Para el código 5, descarga el reporte y solicita confirmación con SweetAlert
antes de enviar la carga parcial; al cancelar no envía la solicitud. Una
respuesta de carga parcial con código 2 sin `f` se muestra sin descargar
otro reporte. Los fallos de descarga, activación y carga parcial se propagan
al invocador; la carga parcial fallida también muestra el error de inserción.
La variante con múltiples archivos y `selectors` sigue pendiente.

`SuccessTableService` (`frontend/src/app/shared/success-table/success-table.service.ts`)
implementa `activateSuccess` y `activateTable` con DataTables, búsqueda, ordenamiento, paginación,
adaptación responsiva y botones de copia y exportación a Excel. Después de
renderizar el mensaje, pasa el elemento `HTMLTableElement` a
`await activateSuccess(tabla)` para resultados o `await activateTable(tabla)`
para errores. Los archivos Excel se llaman respectivamente `Respuesta ICMTools.xlsx`
y `Errores en carga de xlsx.xlsx`. Cada método devuelve la API de DataTables para
destruir la instancia antes de retirar o reemplazar la tabla. Reactivar la misma
tabla destruye primero su instancia anterior. Localiza la tabla dentro del
contenedor de la pantalla en lugar de depender de `#Table`: la sanitización de
`[innerHTML]` elimina los atributos `id`. La exportación y la copia incluyen
todas las páginas de los resultados filtrados. Para las tablas sin encabezados,
como las devueltas por la validación de archivos, se crean encabezados a partir
de la primera fila; una tabla sin encabezados ni filas produce un error.
Tiendas Ganadoras activa estas tablas al mostrar los mensajes de importación.

En Tiendas Ganadoras, el botón de importación verifica la existencia del archivo,
valida `PLAZA`, `TIENDA` y `CONCURSO`, envía `FileType` y la extensión al
endpoint de inserción, procesa la respuesta y limpia el archivo cargado. La
carga parcial solicita confirmación antes de llamar a `uploaddata`. Otros módulos
todavía deben conectar estos servicios a sus propios formularios.

### Configuración de ambientes

El backend contempla tres ambientes:

  Ambiente     Perfil Spring   Archivo
  ------------ --------------- -----------------------
  Desarrollo   `dev`           `application-dev.yml`
  Calidad      `qa`            `application-qa.yml`
  Producción   `prd`           `application-prd.yml`

La configuración se distribuye de la siguiente manera:

-   `application.yml`: configuración general compartida, como puerto,
    contexto de la API y URL base de ICM.
-   `application-dev.yml`: configuración específica de desarrollo.
-   `application-qa.yml`: configuración específica de calidad.
-   `application-prd.yml`: configuración específica de producción.

El perfil activo determina los valores específicos que utilizará la
aplicación, incluyendo el modelo de ICM correspondiente al ambiente.

**Variables de entorno**

El token de autenticación de ICM se configura mediante la variable de
entorno:

``` text
ICM_TOKEN
```

Este valor no debe almacenarse directamente en los archivos YAML ni
subirse al repositorio.

### Consultas de tablas en ICM

En la migración desde VB.NET, `IcmTableService` reemplazará a
`WebServiceICMGeneral` para consultar tablas de ICM. Inyecta el servicio
de Spring por constructor y utiliza `getTableAsJson` indicando el nombre de
la tabla, las columnas y el modelo:

```java
String jerarquia = icmTableService.getTableAsJson(
        "CfgStoreHierarchy",
        List.of("IDStore", "IDZone", "IDSociety", "IDPersonalDivision"),
        model);
```

El método devuelve un `String` que contiene un arreglo JSON, no un
`DataTable`. Actualmente consulta las columnas indicadas de la tabla completa,
sin aceptar filtros o parámetros `WHERE`; verifica cada uso anterior de
`WebServiceICMGeneral` antes de migrarlo y no supongas que este método cubre
otras operaciones o consultas filtradas. La selección o conversión del modelo
corresponde al flujo que invoca el servicio.

### Ejecutar desde Visual Studio Code

1.  Presionar **Ctrl + Shift + D** para abrir la vista **Run and
    Debug**.
2.  En el selector de configuraciones, elegir el ambiente que se desea
    ejecutar:
    -   `BackendIcmtools-DEV`
    -   `BackendIcmtools-QA`
    -   `BackendIcmtools-PRD`
3.  Presionar **F5** o seleccionar **Start Debugging**.

La configuración seleccionada activa el perfil Spring correspondiente
(`dev`, `qa` o `prd`). Al iniciar el backend desde VS Code, los tres perfiles
cargan las variables de `backend/.env`, no del `.env` de la raíz.


Los endpoints consumidos por el frontend deben implementarse en el backend bajo `/api/shared/*` y `/api/files/*`.

### Carga de Enfoque

Usa el perfil de lanzamiento correspondiente y proporciona `ICM_TOKEN` en el
entorno. El backend no importa automáticamente el archivo `.env`.

Con una sesión iniciada, Enfoque acepta CSV y XLSX de hasta 100 MB con las
columnas descritas en su guía. En **Enfoque** y **MTTV Entrada Enfoque**, el botón
**Documentación** abre el manual de ayuda de legacy correspondiente, con sus
capturas, avisos y validaciones, y las fechas actualizadas a diciembre de 2026.
**Carga** regresa al formulario correspondiente.

La plantilla de Enfoque tiene las
columnas `IDStore`, `Date` y `Value`. La pantalla sube el archivo a
`POST /api/enfoque/uploadfile`, valida con `POST /api/enfoque/validate` y luego envía JSON
a `POST /api/enfoque/insertar` con la sesión del usuario.
Al elegir una sociedad, la pantalla consulta `GET /api/shared/personneldivisions?Society=...`.
El correo y el modelo para esa consulta provienen de la sesión.
Si falta un encabezado en Enfoque, la validación muestra «Nombres de columnas incorrectos»
y los títulos esperados en orden: `IDStore`, `Date`, `Value`.
Dentro de un mismo CSV o XLSX, Enfoque conserva la primera fila y omite las copias sin aviso
si coinciden los tres valores leídos (`IDStore`, `Date` y `Value`). Si cambia `Value`, se procesan ambas filas.
En los CSV y XLSX de Enfoque, la columna `Date` acepta `dd/MM/yyyy`, `dd-MM-yyyy` o `yyyy-MM-dd`.
Por ejemplo, `01/04/2025`, `01-04-2025` y `2025-04-01` representan el 1 de abril de 2025. En XLSX también se admite una celda
de fecha con el formato regional integrado «Fecha corta» de Excel.
Para comprobar y validar una carga, ambos usan solo el archivo del usuario de sesión.
El controlador está en `com.icmtools.enfoque.application.service`.
La recarga de catálogos está desactivada por defecto. Para habilitarla,
configura `icmtools.enfoque.actualizar-catalogos=true`: Enfoque consulta la
misma API de ICM que Tiendas y guarda ambos catálogos en PostgreSQL mediante
`PostgresConnectionFactory`. Ya no se usa `icmtools.icm.url`.
Las validaciones conservan el detalle necesario para corregir el archivo. En ambas pantallas,
la carga exitosa conserva la tabla **Estatus / Mensaje**, con búsqueda, copia y exportación,
sin la fila de cantidades. Como en Tiendas Ganadoras, el contador al pie indica cuántas filas
muestra la tabla de éxito, carga parcial o error. La advertencia de carga parcial
muestra también **Estatus / Mensaje**. En **Enfoque** la primera fila es **Cantidad de registros**,
con los registros enviados, insertados e inválidos; en **MTTV Entrada Enfoque** no incluye esa fila. Cuando no hay datos válidos
para importar, **Detalle de problemas** muestra una tabla **Problema / Detalles** sin conteos.
Si hay registros inválidos,
una carga parcial descarga automáticamente el Excel de registros inválidos.
Si falla la descarga, el botón permite reintentar sin repetir la importación.
Si se necesita un destinatario adicional para la confirmación, configura
`icmtools.mail.to` en el entorno de despliegue.
La confirmación se envía por la API de correo de ICM con la plantilla 12 y un
Excel adjunto. Si falla el correo, se registra el incidente y continúa el envío SFTP.
En Enfoque y MTTV Entrada Enfoque, la carga y el correo de confirmación usan
`icm.femcoep` del perfil activo del backend. El envío PGP/SFTP respeta el modelo
de la sesión, como en Tiendas Ganadoras. Solo si no hay modelo o es `DEBUG`,
el envío usa `femcoepdev`, independientemente del perfil activo.

### Carga de MTTV Entrada Enfoque

Comparte el panel y el flujo de validación de Enfoque, pero usa su propia
plantilla (`TDA`, `ENFOQ`, `BEGDA`, `ENDDA`) y guarda la carga por usuario en
`MTTVEntradaEnfoque`. En CSV y XLSX, si se repiten los cuatro valores de una fila,
solo se procesa la primera aparición, sin marcar las copias como errores. Una misma
tienda puede aparecer varias veces si cambia el enfoque o alguna fecha.
Al validar e importar CSV UTF-8 de Excel, solo Enfoque y MTTV Entrada Enfoque
retiran la marca inicial de codificación (BOM) si está presente.
Enfoque define sus reglas de archivo en su servicio y MTTV Entrada Enfoque en su controlador.
Cada pantalla usa la misma lectura al validar y al importar, sin cambiar el lector de otros módulos.
Si una fila con datos tiene campos vacíos, ambas pantallas indican la fila y muestran
«La fila debe tener todas sus celdas con información o estar completamente vacía».
La importación no se inicia. Las filas totalmente vacías se ignoran.
En ambas pantallas se muestra «Seleccione filtros y archivo para la carga.» antes de iniciar la importación.
El botón «Iniciar Importación» permanece deshabilitado hasta que se selecciona un archivo válido.
Como en Tiendas, seleccionar un archivo de 0 bytes muestra «El archivo no puede estar vacío.»
y bloquea la subida. Si el archivo solo contiene encabezados, la validación del servidor
muestra «Archivo vacío / El archivo está vacío.» en la tabla de problemas.
Tras `POST /api/mttventradaenfoque/uploadfile` y la
validación con `POST /api/mttventradaenfoque/validate`, `POST /api/mttventradaenfoque/insertdata` consulta
`CatStore.IDStore` en el modelo de la sesión y pasa el catálogo y las filas
a `public.z_mt_inc_variable_entrada_enfoque`. Sociedad y División de Personal
muestran únicamente `(!)TODAS` (valor `-1`); la pantalla no consulta esos catálogos
ni envía esos filtros a la función. Para probar Enfoque o MTTV Entrada Enfoque en local,
entra primero a `/login` con el backend en `dev` o `qa`. Ninguna de las dos pantallas
crea una sesión ni reintenta la petición al recibir un 401. Los rechazos se pueden descargar
en Excel. Si hay filas aceptadas, la configuración PGP/SFTP `EntradaEnfoque`
exporta desde `FEMCOEPSAP_ENFOQUE_TDA`. Las cargas completas y parciales usan
la confirmación con asunto `MultiTienda Variable Entrada Enfoque` (plantilla 12, usuario de sesión y
destinatario adicional `icmtools.mail.to`). El Excel adjunto detalla las filas
enviadas en esa carga de MTTV, no solo las aceptadas. El reporte de rechazados
es independiente del adjunto. No se envía correo si ninguna fila fue aceptada.

### Conexión a PostgreSQL

Los perfiles `dev` y `qa` usan la misma conexión PostgreSQL, configurada mediante
`PGSQL_CONNECTION`. El modelo de la sesión determina qué catálogos se consultan en ICM,
no qué base PostgreSQL se utiliza. No agregues credenciales reales al
repositorio; usa variables de entorno o un almacén de secretos para los valores
sensibles.

Para ejecutar consultas, reutiliza `PostgresConnectionFactory`, que es un
componente de Spring y crea el `DataSource` a partir de esas propiedades.
Inyecta la fábrica por constructor en los servicios administrados por Spring;
no crees el servicio con `new` ni abras conexiones con credenciales escritas
directamente en el código. Por ejemplo:

```java
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import javax.sql.DataSource;

import com.icmtools.backend.config.PostgresConnectionFactory;
import org.springframework.stereotype.Service;

@Service
public class MiServicio {
    private final DataSource dataSource;

    public MiServicio(PostgresConnectionFactory connectionFactory) {
        this.dataSource = connectionFactory.createDataSource();
    }

    public void consultar() throws SQLException {
        String sql = "SELECT columna FROM esquema.mi_tabla WHERE id = ?";
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, 123L);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    // Procesar cada fila.
                }
            }
        }
    }
}
```

El ejemplo cierra conexiones, sentencias y resultados con try-with-resources y
usa parámetros `?` para los valores de la consulta. `@Value("${PGSQL_CONNECTION}")`
obtiene solo la URL; no crea una conexión ni un `DataSource`. Para una nueva
clase que necesite consultar PostgreSQL, prefiere inyectar
`PostgresConnectionFactory` y seguir el patrón de `PostgreService`.

### Variables de sesión HTTP

En el backend, los datos de sesión se obtienen de `HttpSession`. Dentro de un
controlador se puede recibir `HttpServletRequest` como parámetro; en un servicio
que se ejecuta durante una solicitud HTTP, se puede seguir el patrón de `Log`
y `EnvioPGPClass` con `RequestContextHolder`:

```java
import com.icmtools.backend.appcode.User;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
HttpSession session = attributes instanceof ServletRequestAttributes servletAttributes
        ? servletAttributes.getRequest().getSession(false) : null;
Object sessionUser = session == null ? null : session.getAttribute("User");

if (sessionUser == null) {
    throw new IllegalStateException("Usuario no disponible o sesión expirada");
}
if (!(sessionUser instanceof User user)) {
    throw new IllegalStateException("El atributo User de la sesión tiene un tipo incompatible");
}
String email = user.getEmail();
String modelo = user.getModel();
```

`getSession(false)` no crea una sesión: devuelve `null` si no existe. También
puede faltar el contexto HTTP, por ejemplo en una tarea en segundo plano, y
`getAttribute` devuelve `null` si el atributo no existe. Maneja estos casos
según el contrato del método; no los consideres automáticamente un inicio de
sesión válido. Verifica el tipo antes de convertir cualquier atributo.

El atributo `"User"` se espera como `com.icmtools.backend.appcode.User`, que
expone `getEmail()`, `getModel()`, `getName()`, `isAuthenticated()` y
`getDataBase()`. `Log` también consulta los atributos `"Sociedad"` y
`"DivisionPersonal"` como cadenas. Los nombres distinguen mayúsculas y
minúsculas. La autenticación y la creación del atributo de sesión aún no están
implementadas en `User.authenticate()`; la presencia de `User` por sí sola no
demuestra que se haya autenticado. No registres credenciales ni datos sensibles
de sesión.

### Carpeta UploadedFiles

`FileController` (`com.icmtools.files.controllers`) expone operaciones HTTP de
archivos y delega en `FileService` (`com.icmtools.files.application.services`).
Para leer un archivo desde otro modulo, inyecta `FileService` y usa
`getExcelArray(module, extension, userEmail, allowDuplicateEntries)`. Lee CSV o
XLSX y devuelve `Object[][]`, o `null` si no encuentra el archivo o los
parametros de ruta no son validos. Las filas duplicadas se conservan cuando
`allowDuplicateEntries` es `true`. Solo busca el archivo del correo indicado
o, si no se indica, del usuario en sesión. El lector devuelve las fechas de
Excel como `dd/MM/yyyy` y conserva el texto de las demás celdas. La validación
en `/files/validate` usa las columnas, tipos y campos opcionales de la
solicitud; cada pantalla interpreta sus datos de negocio.
Para generar un reporte, `buildXlsx(rows, module)` recibe filas con nombres de
columnas comunes y devuelve la ruta de un XLSX con nombre único en la carpeta
`Reportes` del módulo. Los valores se escriben como texto y los nulos como celdas vacías.
En Tiendas Ganadoras, `insertdata` devuelve la ruta del reporte en `f` cuando
corresponde, y carga y envía la información por SFTP cuando la validación es
completa. El frontend de esa pantalla integra este flujo de importación.

Por defecto, la carpeta se encuentra en `./data/UploadedFiles`, relativa al
directorio de trabajo desde el que se inicia el backend. Por ejemplo:

- Si se inicia desde la raíz del repositorio: `<repositorio>/data/UploadedFiles`.
- Si se inicia desde `backend`: `<repositorio>/backend/data/UploadedFiles`.

Los archivos CSV temporales de `Log` se guardan en esa carpeta y los archivos
de Tiendas Ganadoras en su subcarpeta `TiendasGanadoras`. Las carpetas se crean
al guardar el primer archivo. Se puede cambiar la ruta base mediante la
propiedad `app.uploaded-files-dir` o la variable de entorno
`APP_UPLOADED_FILES_DIR`. Los archivos no se eliminan automáticamente.

### Servicio compartido PGP y SFTP

`PgpSftpService` recibe un nombre base, encabezados, filas de texto y
`PgpSftpSettings` para el destino. Genera un CSV UTF-8 con encabezados y finales
de línea CRLF, lo comprime con ZIP y cifra con OpenPGP AES-256 y protección de
integridad. El nombre interno PGP es `data.csv` y el nombre remoto final es
`<nombre>.csv.pgp`. Las filas deben contener el mismo número de campos que los
encabezados; los valores `null` se escriben como campos vacíos. El módulo
llamador debe convertir fechas, números y otros valores a texto en el formato
que requiera el receptor.

El método `send` acepta el modelo para seleccionar la sección
`SFTPConfig_<modelo>` y las claves correspondientes. Los modelos que terminan en
`qa`, `dev` o `prd` usan respectivamente `Key_SSH_qa`, `Key_SSH_dev` o
`Key_SSH_prd`; `prd` usa `Key_PGP` y los demás `Key_PGP_alter`. Las claves se
leen desde las propiedades Base64 y se decodifican automáticamente. No se deben
incluir claves ni credenciales en el repositorio. La clave SSH debe estar en un
formato compatible con SSHJ y no llevar
contraseña. Para igualar el comportamiento de la aplicación anterior, la conexión
SFTP no verifica la identidad del servidor; esto permite que un servidor
suplantado intercepte los datos. El servicio registra una advertencia al conectar.

En `backend/src/main/resources/application.yml` hay una plantilla con
las secciones de claves y los destinos QA, DEV, PRD y DEBUG de la configuración
original. Las claves Base64 y contraseñas se proporcionan mediante las variables
de entorno indicadas, no deben guardarse en el repositorio. El modelo `DEBUG`
debe resolverse al modelo predeterminado antes de llamar al servicio: al no
terminar en `qa`, `dev` o `prd` no determina qué clave SSH utilizar. El flujo
actual utiliza autenticación SSH por clave y cifrado
con clave pública PGP; no utiliza contraseñas SFTP ni claves privadas PGP.

Solo se guarda temporalmente el archivo cifrado, que se elimina también si
falla el envío. El archivo remoto se carga con un nombre temporal único y después
se renombra. Para mantener el comportamiento anterior, si ya existe el nombre
final se elimina antes de renombrar: la sustitución no es atómica y un error de
renombrado puede dejar el archivo anterior ausente. El servicio propaga los
errores al llamador.

`EnvioPGPClass.enviar()` carga los valores de la pantalla, consulta los datos,
envía el archivo y registra el resultado. Obtiene el atributo `User` de la
sesión HTTP sin crear una sesión nueva; si no existe, registra el intento como
fallido. Un modelo de usuario vacío o `DEBUG` usa el modelo por omisión de la
pantalla. Los errores de envío se registran antes de propagarse, mientras que
una consulta sin registros no se considera un error.

`EnvioPGPClass` contiene estado mutable y es un bean de alcance `prototype`.
Obtén una instancia nueva para cada operación, por ejemplo inyectando
`ObjectProvider<EnvioPGPClass>` y llamando a `getObject()`; no la compartas
entre solicitudes ni inyectes una única instancia en un servicio singleton
para reutilizarla. `TiendasGanadorasController` sigue este patron en su metodo
privado `sendSftp()`, que selecciona la pantalla `TiendasGanadoras` y llama a
`enviar()`. El endpoint `POST /api/tiendasganadoras/uploaddata` requiere un
usuario de sesion, genera el mensaje `CargaParcial`, ejecuta
`CALL tiendasganadoras_cargar();` y despues invoca `sendSftp()`. Devuelve
`{"d": 2, "r": "<mensaje HTML>"}` si termina correctamente; los errores se
registran con el modulo `TiendasGanadorasController` y el evento `UploadData`
y producen HTTP 500. Si tambien falla el registro, se conserva ese fallo como
excepcion suprimida de la causa original.

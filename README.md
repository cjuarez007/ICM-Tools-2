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
- `loadPeriods(model)` consulta `/api/shared/periods` con el modelo recibido.
  Por defecto utiliza el filtro `2` (las últimas tres semanas
  completas y los periodos de nómina crítica); una respuesta sin contenido se
  presenta como lista vacía. Para `DEBUG` se usa el modelo `femcoepqa` en esta
  consulta; los catálogos de sociedades y divisiones usan `femcoepdev`.
- `insertData(apiUrl)` envía un cuerpo vacío; todavía no permite enviar
  `FileType` y `Extension`.

#### Carga del combo de periodos

En Bonos de Transporte, la pantalla consulta `GET /api/bonostransporte/access`
al inicializarse. Si no hay sesión válida redirige a `/login`; si hay sesión,
recibe el modelo y lo envía a `SharedService.loadPeriods(model)`. Convierte cada
respuesta (`periodId`, `periodName`) en una
opción (`value`, `label`). La plantilla activa el tercer filtro del
`PanelCargaBonosTransporte` con `mostrarTercerFiltro`, le pasa las opciones,
el estado de carga y el mensaje de error, y sincroniza la selección mediante
`tercerFiltroChange`.

Para utilizar este patrón en otra pantalla:

1. Obtén el modelo del usuario, inyecta `SharedService`, carga los periodos al
   inicializar el componente y convierte la respuesta a opciones para el panel. Gestiona también los
   estados de carga y error y guarda la selección del usuario.
2. Usa una sesión HTTP con el atributo `User`, correo y modelo válidos. En
   desarrollo, abre `/login` y pulsa **Ir a Inicio** antes de entrar a la
   pantalla. La sesión debe ser accesible desde el mismo origen utilizado por
   `/api/shared/periods`.
3. En `SharedController.getExternalPeriods`, revisa que el modelo asignado a
   `DEBUG` corresponda al entorno ICM que deseas consultar. Actualmente es
   `femcoepqa`; los demás modelos se toman del parámetro `model`.
4. Comprueba los datos del modelo en ICM si el combo queda vacío. El parámetro
   opcional `limit` determina el rango de periodos externos: `0` consulta el
   año actual y el anterior; `1`, los meses cercanos; y `2` (por defecto), las
   tres semanas completas anteriores. Además se incluyen los periodos de
   nómina crítica. Las consultas están en `PeriodService`; una respuesta HTTP
   `204` significa que no se encontraron periodos. El endpoint de acceso de
   Bonos de Transporte responde `401` si falta una sesión válida.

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
- Define la ruta común de la pantalla una sola vez en `private readonly pageUrl`,
  por ejemplo `'/api/tiendasganadoras'`. Inyecta `ConfigService` y construye
  `baseUrl` mediante un getter que combine la `apiUrl` actual con `pageUrl`,
  quitando las barras finales de `apiUrl` para evitar barras duplicadas:

  ```typescript
  private readonly config = inject(ConfigService);
  private readonly pageUrl = '/api/tiendasganadoras';

  private get baseUrl(): string {
    return `${this.config.apiUrl.replace(/\/+$/, '')}${this.pageUrl}`;
  }
  ```

  Cada método agrega la ruta de su operación, por ejemplo,
  `` `${this.baseUrl}/access` ``. El getter lee el valor actual en cada petición.
  `ConfigService` carga `apiUrlDev` de
  `frontend/src/app/shared/config/config.json` al iniciar la aplicación;
  la selección de QA o producción aún no está implementada.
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
se presentan mediante `errorMessage` y `errorDetail`. Si la comprobación devuelve
HTML en `d`, se muestra como detalle de formato; si devuelve `false`, el
contenido de formato queda vacío. Se invoca `activateTable` cuando se
proporciona y se muestra `m` como detalle cuando contiene un mensaje. Bonos
de Transporte proporciona el callback para activar las tablas de errores.
El indicador compartido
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

`QueriesICM` (`shared/queriesicm/infrastructure`) consulta una plantilla por ID
mediante `GetICMToolsQueryICM(?)` en PostgreSQL y la ejecuta con
`RestIcmClient` en el modelo indicado. Devuelve `IcmQueryResponseDto`, cuyas
columnas y filas pueden convertirse a un record con `IcmQueryMapper`.

Los parámetros opcionales son valores de texto: la plantilla debe usar cada
marcador como literal completo, por ejemplo `WHERE "Name_" = '@periodo'`,
y el mapa debe contener la clave `@periodo`. Se duplican las comillas simples
en los valores; se rechazan barras invertidas, caracteres de control, valores
mayores de 1024 caracteres, valores faltantes para marcadores de la plantilla y
posiciones de marcadores distintas del literal completo. Los parámetros
enviados que no aparezcan en la plantilla se ignoran, pero siguen sujetos a
validación. También se rechazan comentarios,
literales con barras invertidas y literales delimitados por dólar en la
plantilla, que requieren otro análisis. Las plantillas deben provenir de
fuentes confiables y la protección de los valores depende de la sintaxis de
literales SQL compatible con PostgreSQL; esto no equivale a parámetros
vinculados. El método no adapta ni crea consultas, ni convierte `DEBUG`:
corresponde a cada flujo seleccionar el modelo y verificar que la plantilla
almacenada sea la esperada.

Bonos de Transporte expone `GET /api/bonostransporte/societies` para consultar
las sociedades con la plantilla de ID `6`. El endpoint obtiene el correo y el
modelo de la sesión, sustituye `@Usuario` por el correo y usa `femcoepdev`
cuando el modelo es `DEBUG`. Si la plantilla usa `'@Usuario'`, debe ser un
literal completo; si no lo usa, no se aplica ningún filtro de usuario por ese
parámetro, por lo que se deben verificar los permisos y filtros de la consulta.
La plantilla debe devolver las columnas `idsociety` y `description`; el endpoint
devuelve `IDSociety` y `Description`. La consulta de sociedades de ID `6`
todavía debe completarse en PostgreSQL. Este endpoint es independiente del
catálogo compartido y alimenta el selector de sociedad de Bonos de Transporte.

`GET /api/bonostransporte/personneldivisions?Society=...` consulta la plantilla
de ID `5` para las divisiones de personal. Usa el correo y modelo de la sesión,
resuelve `DEBUG` a `femcoepdev` y proporciona `@Usuario` y `@Sociedad`.
La plantilla debe devolver `PersonalDivision` y `Description`; el endpoint
responde con `personalDivision` y `description`. Como `QueriesICM` ignora
parámetros que no aparezcan en la plantilla, verifica que esta aplique los
filtros y permisos necesarios. El selector de Bonos de Transporte consulta este
endpoint al cambiar de sociedad, cancela solicitudes anteriores y limpia las
divisiones seleccionadas; muestra los estados de carga y error.

Al seleccionar un archivo CSV o XLSX de hasta 100 MB, Bonos de Transporte lo
envía a `POST /api/bonostransporte/uploadfile`. El servidor requiere una sesión
con correo válido y lo guarda en `app.uploaded-files-dir/BonosTransporte` con
el correo de la sesión y la extensión. La comprobación y lectura se limitan al
archivo de ese usuario. Los archivos vacíos o con extensión no permitida se
rechazan al seleccionarlos y se muestra el aviso en el panel de detalle de
problemas. La importación solo
se inicia tras una carga exitosa. Si la sesión ha expirado, la
pantalla redirige al inicio de sesión. El evento
de carga no registra el nombre original para evitar exponer datos personales.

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
(`dev`, `qa` o `prd`).


Los endpoints consumidos por el frontend deben implementarse en el backend bajo `/api/shared/*` y `/api/files/*`.

### Carga de Enfoque

Usa el perfil de lanzamiento correspondiente y proporciona `ICM_TOKEN` en el
entorno. El backend no importa automáticamente el archivo `.env`.

Con una sesión iniciada, Enfoque acepta CSV y XLSX de hasta 100 MB con las
columnas `IDStore`, `Date` y `Value`. La pantalla sube el archivo a
`POST /api/enfoque/uploadfile`, usa la validación compartida y luego envía JSON
a `POST /api/enfoque/insertar` con la sesión del usuario.
Al elegir una sociedad, la pantalla consulta `GET /api/shared/personneldivisions?Society=...`.
El correo y el modelo para esa consulta provienen de la sesión.
Enfoque y Tiendas usan las mismas reglas de lectura y validación de fechas.
Para comprobar y validar una carga, ambos usan solo el archivo del usuario de sesión.
El controlador está en `com.icmtools.enfoque.application.service`.
La recarga de catálogos está desactivada por defecto. Para habilitarla,
configura `icmtools.enfoque.actualizar-catalogos=true`: Enfoque consulta la
misma API de ICM que Tiendas y guarda ambos catálogos en PostgreSQL mediante
`PostgresConnectionFactory`. Ya no se usa `icmtools.icm.url`. El panel muestra los resultados
con los mismos mensajes que Tiendas y permite descargar los registros inválidos.
Si se necesita un destinatario adicional para la confirmación, configura
`icmtools.mail.to` en el entorno de despliegue.
Enfoque solicita el envío de la plantilla `12`, con un reporte XLSX adjunto,
cuando la carga es completa o parcial. Si no hay registros válidos, no envía
la confirmación. Un error de correo se registra y no interrumpe la carga.

### Notificaciones de carga por correo

El componente compartido
[`NotificacionCarga`](backend/src/main/java/com/icmtools/shared/notificacioncarga/infrastructure/NotificacionCarga.java)
permite solicitar una notificación desde las pantallas que lo integren. No es
un endpoint: se inyecta como dependencia y se invoca después de determinar el
resultado de la carga.

```java
import com.icmtools.shared.notificacioncarga.infrastructure.NotificacionCarga.TipoCarga;

notificacionCarga.enviar(TipoCarga.COMPLETA, "Nombre del incentivo");
notificacionCarga.enviar(TipoCarga.PARCIAL, "Nombre del incentivo");
```

La aplicación que lo llama debe elegir **una** de las opciones según el
resultado de su proceso:

| Tipo | Plantilla | Uso |
| --- | --- | --- |
| `COMPLETA` | `25` | Carga completa. |
| `PARCIAL` | `26` | Carga parcial, cuando la pantalla admita ese resultado. |

El componente obtiene el destinatario del atributo `User` de la sesión HTTP y
reemplaza `@NombreIncentivo` en el asunto y cuerpo de la plantilla. Envía con
el modelo `femcoepprd` y sin adjunto. Bonos de Transporte utiliza este
componente solo cuando la validación termina sin conflictos: no tiene cargas
parciales y no envía esta notificación si hay errores. Enfoque conserva por
ahora su flujo de confirmación con la plantilla `12`, descrito arriba.

[`EnvioCorreoService`](backend/src/main/java/com/icmtools/shared/plantillacorreo/application/services/EnvioCorreoService.java)
consulta las plantillas mediante `public."PlantillaCorreoTest"(id)`, concatena
los destinatarios y CC recibidos por parámetro con los de la plantilla y
solicita el envío en formato HTML a ICM. El modelo por defecto es
`femcoepprd`; sus sobrecargas también permiten proporcionar un modelo
explícito, que no puede ser nulo ni vacío.

Si falla la notificación de carga, se intenta registrar el error en el log de
aplicación de PostgreSQL, con evento `EnvioCorreo` y tipo `Error`, sin
interrumpir la carga. Si falla ese registro, se informa en el log del backend.
Una solicitud aceptada por ICM no garantiza por sí sola la entrega al buzón.

### Conexión a PostgreSQL

La configuración del backend utiliza `PGSQL_CONNECTION`, `PGSQL_USERNAME` y
`PGSQL_PASSWORD`, definidas en `backend/src/main/resources/application.yml`
o proporcionadas como variables de entorno. No agregues credenciales reales al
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

#### Endpoint de acceso por pantalla

Cada pantalla debe exponer un endpoint llamado `access` en su controlador para
comprobar la sesión al entrar. El controlador debe usar `getSession(false)` y
verificar que el atributo `User` tenga el tipo y los datos requeridos por la
pantalla. Si no hay una sesión válida, responde HTTP `401`; si la hay, responde
HTTP `200` con los datos necesarios para iniciar la pantalla, sin exponer
credenciales ni información innecesaria.

Tras validar la sesión y antes de responder con éxito, registra el acceso
mediante `Log.insertLog`, usando el nombre de la pantalla, el evento `ACCESO`
y una descripción de la actividad. No registres credenciales ni datos sensibles
en la descripción; si falla el registro, propaga el error en lugar de confirmar
el acceso como exitoso. Por ejemplo, Bonos de Transporte utiliza
`log.insertLog("Bonos Transporte", "ACCESO", "Acceso a Bono de Transporte")`.
No registres un acceso exitoso cuando la sesión no sea válida.

El frontend debe invocar `access` desde el servicio de la pantalla antes de
cargar catálogos o habilitar operaciones. Ante un `401`, debe redirigir al
login; ante otros errores, debe mostrar un mensaje y mantener el acceso
deshabilitado. Los demás endpoints protegidos también deben validar la sesión
en cada solicitud: la comprobación inicial no sustituye la autorización ni
protege contra una sesión que expire después.

Como referencias, Bonos de Transporte usa `GET /api/bonostransporte/access` y
devuelve el modelo de la sesión; Tiendas Ganadoras usa
`POST /api/tiendasganadoras/access` y devuelve la página de login configurada.
La existencia de `User` no reemplaza la autenticación real, todavía pendiente
de integración.

### Sanitización compartida

La clase [SanitizacionClass](backend/src/main/java/com/icmtools/shared/sanitización/SanitizacionClass.java)
es un componente de Spring que puede inyectarse por constructor en otros
servicios y controladores. Centraliza las funciones de sanitización migradas:

- `sanitizePathComponents(fileType, extension)` valida el módulo contra la
  lista interna de módulos permitidos, sin distinguir mayúsculas, y devuelve
  un arreglo con el nombre autorizado en el índice 0 y la extensión
  normalizada en el índice 1. Acepta `.csv`, `.xlsx` y `.xls`; rechaza módulos
  o extensiones no permitidos con `IllegalArgumentException` y reporta errores
  internos con `IllegalStateException`.
- `getSafeExtension(extension)` normaliza mayúsculas y espacios alrededor de
  la extensión y devuelve `INVALID` si no está permitida. La entrada no debe
  ser nula.
- `textoADouble(valor)` interpreta el número usando la configuración regional
  de formato de Java y devuelve `0` para un valor nulo o no convertible. Esta
  conversión no distingue un cero válido de una entrada inválida.

Por ejemplo, para validar los componentes antes de leer un archivo:

```java
String[] partes = sanitizacion.sanitizePathComponents(fileType, extension);
String modulo = partes[0];
String extensionSegura = partes[1];
```

La validación de extensión no garantiza que el lector soporte el archivo:
actualmente `FileService.getExcelArray` solo admite CSV y XLSX, no XLS.
La clase no reemplaza la comprobación de rutas y permisos al acceder a archivos.

### Carpeta UploadedFiles

`FileController` (`com.icmtools.files.controllers`) expone operaciones HTTP de
archivos y delega en `FileService` (`com.icmtools.files.application.services`).
Para leer un archivo desde otro modulo, inyecta `FileService` y usa
`getExcelArray(module, extension, userEmail, allowDuplicateEntries)`. Lee CSV o
XLSX y devuelve `Object[][]`, o `null` si no encuentra el archivo o los
parametros de ruta no son validos. Las filas duplicadas se conservan cuando
`allowDuplicateEntries` es `true`. Con un correo explicito solo busca el
archivo de ese usuario; no usa el archivo de otro usuario como alternativa.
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

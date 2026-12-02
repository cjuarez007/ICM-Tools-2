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

### Requisitos

Antes de ejecutar el backend, asegúrate de contar con:

-   JDK 21.
-   Visual Studio Code.
-   Extensiones de Java para VS Code.
-   Spring Boot Extension Pack (recomendado).

El proyecto incluye Maven Wrapper, por lo que no es necesario instalar
Maven globalmente.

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

### Ejecutar desde Visual Studio Code

1.  Abrir la raíz del repositorio en VS Code y presionar **Ctrl + Shift + D**.
2.  Elegir **Backend + Frontend - DEV**, **Backend + Frontend - QA** o
    **Backend + Frontend - PRD** para iniciar Spring Boot y Angular juntos.
    El sufijo indica el perfil del backend; Angular se ejecuta localmente.
    Esta opción requiere tener instaladas las dependencias del frontend.
    Para iniciar solo el backend, elegir **Backend - elegir entorno**. Para usar un
    ambiente fijo sin que pregunte, elegir una de estas configuraciones:
    -   `BackendIcmtools-DEV`
    -   `BackendIcmtools-QA`
    -   `BackendIcmtools-PRD`
3.  Presionar **F5** y, si aparece el selector, elegir el perfil de Spring.
    Si se iniciaron ambos, abrir <http://localhost:4200> cuando Angular esté listo.
    **Shift + F5** detiene ambas sesiones.

La configuración seleccionada activa el perfil Spring correspondiente
(`dev`, `qa` o `prd`).


Los endpoints consumidos por el frontend deben implementarse en el backend bajo `/api/shared/*` y `/api/files/*`.

Los archivos de carga se guardan por defecto en `backend/UploadedFiles` al
ejecutar el backend desde su directorio. La propiedad `app.uploaded-files-dir`
permite cambiar ese directorio tanto para los archivos como para Enfoque.
En Enfoque, después de validar el archivo se inicia automáticamente la
importación; el resultado puede ser completo, parcial o sin registros importados.
Para importar se requiere una sesión autenticada o el usuario de desarrollo
configurado. Si se configura `icmtools.icm`, la importación también vacía y
recarga los catálogos de Enfoque en PostgreSQL.

### Conexión a PostgreSQL

Al ejecutar el backend desde `backend`, se puede configurar PostgreSQL en
`backend/.env` como propiedades separadas:

```properties
Host=servidor
Port=5432
Database=base
Username=usuario
Password=contraseña
SslMode=Require
```

También se admite una sola línea `Host=servidor;Port=5432;Database=base;Username=usuario;Password=contraseña;SslMode=Require`.
En ese formato, los valores no pueden contener punto y coma; usa propiedades
separadas si la contraseña contiene ese carácter. Si no se define `Host`, se
mantiene la configuración anterior `PGSQL_CONNECTION`, `PGSQL_USERNAME` y
`PGSQL_PASSWORD`. No agregues credenciales reales al repositorio.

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

Los archivos CSV temporales de `Log` se guardan por defecto en `data/UploadedFiles`, relativo al directorio desde el que se inicia el backend. El directorio se crea cuando se escribe el primer archivo. Se puede cambiar con la propiedad `app.uploaded-files-dir` (o la variable de entorno `APP_UPLOADED_FILES_DIR`). Los archivos no se eliminan automaticamente.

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
para reutilizarla. La pantalla Enfoque la utiliza tras una carga exitosa o
parcial (`EnfoqueController.sendSftp`).

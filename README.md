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

Crear aquí la aplicación backend:

```text
backend/
```

Los endpoints consumidos por el frontend deben implementarse en el backend bajo `/api/shared/*` y `/api/files/*`.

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

El llamador debe seleccionar la configuración correspondiente al modelo y
ambiente: host, puerto, usuario, directorio remoto, clave pública PGP y clave
privada SSH. Si las claves se reciben en Base64, debe decodificarlas antes de
construir `PgpSftpSettings`. No se deben incluir claves ni credenciales en el
repositorio. La clave SSH debe estar en un formato compatible con SSHJ y no llevar
contraseña. Para igualar el comportamiento de la aplicación anterior, la conexión
SFTP no verifica la identidad del servidor; esto permite que un servidor
suplantado intercepte los datos. El servicio registra una advertencia al conectar.

En `backend/src/main/resources/application.properties` hay una plantilla con
las secciones de claves y los destinos QA, DEV, PRD y DEBUG de la configuración
original. Las claves Base64 y contraseñas se proporcionan mediante las variables
de entorno indicadas, no deben guardarse en el repositorio. Las propiedades son
solo una plantilla: todavía falta
implementar su lectura, la selección por modelo y la construcción de
`PgpSftpSettings`. El flujo actual utiliza autenticación SSH por clave y cifrado
con clave pública PGP; no utiliza contraseñas SFTP ni claves privadas PGP.

Solo se guarda temporalmente el archivo cifrado, que se elimina también si
falla el envío. El archivo remoto se carga con un nombre temporal único y después
se renombra. Para mantener el comportamiento anterior, si ya existe el nombre
final se elimina antes de renombrar: la sustitución no es atómica y un error de
renombrado puede dejar el archivo anterior ausente. El servicio propaga los
errores al llamador. No está conectado aún a ningún controlador ni implementa
la consulta de datos, la selección automática por modelo o el registro de envíos.

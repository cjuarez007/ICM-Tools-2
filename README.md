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

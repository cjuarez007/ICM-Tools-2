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

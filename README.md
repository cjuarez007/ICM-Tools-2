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

# IcmTools10

This project was generated using [Angular CLI](https://github.com/angular/angular-cli) version 22.2.5.

## Encabezado

El componente `app-encabezado` usa Angular Material y se muestra en Home.
Sus entradas `titulo`, `entorno` y `correo` permiten personalizar los datos.
Los eventos `entornoClick` y `usuarioClick` permiten conectar las acciones de
los botones; no incluyen menus ni autenticacion.

## Development server

To start a local development server, run:

```bash
ng serve
```

Once the server is running, open your browser and navigate to `http://localhost:4200/`. The application will automatically reload whenever you modify any of the source files.

Para probar la subida de Enfoque, inicia también el backend en el puerto 8080
con `.\mvnw.cmd spring-boot:run` desde `backend`. El servidor de desarrollo
redirige `/api` y `/shared` al backend. Al iniciar la importación, Enfoque
sube y valida el archivo antes de enviarlo a la base de datos. El componente
`component-import-status` muestra el progreso y la tabla de resultados o errores.
Si el servidor genera un archivo de registros inválidos, se puede descargar desde la misma pantalla.

## Code scaffolding

Angular CLI includes powerful code scaffolding tools. To generate a new component, run:

```bash
ng generate component component-name
```

For a complete list of available schematics (such as `components`, `directives`, or `pipes`), run:

```bash
ng generate --help
```

## Building

To build the project run:

```bash
ng build
```

This will compile your project and store the build artifacts in the `dist/` directory. By default, the production build optimizes your application for performance and speed.

## Running unit tests

To execute unit tests with the [Vitest](https://vitest.dev/) test runner, use the following command:

```bash
ng test
```

## Running end-to-end tests

For end-to-end (e2e) testing, run:

```bash
ng e2e
```

Angular CLI does not come with an end-to-end testing framework by default. You can choose one that suits your needs.

## Additional Resources

For more information on using the Angular CLI, including detailed command references, visit the [Angular CLI Overview and Command Reference](https://angular.dev/tools/cli) page.

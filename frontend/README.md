# IcmTools10

This project was generated using [Angular CLI](https://github.com/angular/angular-cli) version 22.2.5.

## Encabezado

El componente `app-encabezado` usa Angular Material y se muestra en Home.
Sus entradas `titulo`, `entorno` y `correo` permiten personalizar los datos.
Los eventos `entornoClick` y `usuarioClick` permiten conectar las acciones de
los botones; no incluyen menus ni autenticacion.

## Menú de carga y documentación

Para agregar una pantalla con guía, registra en `pages` de
[main-routing-module.ts](./src/app/main/main-routing-module.ts) una entrada como
`...paginaConDocumentacion('Enfoque', Enfoque, 'Enfoque', EnfoqueDocumentacion)`.
Esto registra la pantalla y su ruta `/Enfoque/documentacion`. Varias pantallas
pueden compartir el mismo componente de guía. Las rutas sin guía se registran
normalmente y no muestran los botones Carga y Documentación.

## Development server

To start a local development server, run:

```bash
ng serve
```

Once the server is running, open your browser and navigate to `http://localhost:4200/`. The application will automatically reload whenever you modify any of the source files.

En desarrollo local, Enfoque permite entrar sin abrir la pantalla de login. Si la
consulta de sociedades responde `401`, crea una sesión temporal con `POST /api/login`
y reintenta la consulta una vez. Usa el perfil `dev` del backend para probarlo.
Este comportamiento no está activo en compilaciones de producción.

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

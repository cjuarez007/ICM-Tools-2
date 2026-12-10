import { BreakpointObserver } from '@angular/cdk/layout';
import { Component, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute } from '@angular/router';
import { MatSidenav } from '@angular/material/sidenav';
import { map } from 'rxjs';
import type { AccionNavegacionMenu } from '../components/menu/menu';

@Component({
  selector: 'app-main-layout',
  standalone: false,
  templateUrl: './main-layout.html',
  styleUrl: './main-layout.css',
})
export class MainLayout {
  readonly ruta = inject(ActivatedRoute);
  readonly accionesExcepciones: readonly AccionNavegacionMenu[] = [
    {
      etiqueta: 'Carga',
      ruta: '/ExceptionsUpload',
      icono: 'm12 2-7 7h5v8h4V9h5l-7-7ZM3 15v7h18v-7h-3v4H6v-4H3Z',
    },
    {
      etiqueta: 'Configuración',
      ruta: '/ExceptionsConfiguration',
      icono: 'M19.4 13a8 8 0 0 0 0-2l2-1.6-2-3.5-2.4 1a8 8 0 0 0-1.7-1L15 3H9l-.3 2.9a8 8 0 0 0-1.7 1l-2.4-1-2 3.5 2 1.6a8 8 0 0 0 0 2l-2 1.6 2 3.5 2.4-1a8 8 0 0 0 1.7 1L9 21h6l.3-2.9a8 8 0 0 0 1.7-1l2.4 1 2-3.5-2-1.6ZM12 15a3 3 0 1 1 0-6 3 3 0 0 1 0 6Z',
    },
    {
      etiqueta: 'Historial',
      ruta: '/ExceptionsReportHistory',
      icono: 'M13 3a9 9 0 1 1-9 9H1l4-4 4 4H6a7 7 0 1 0 7-7V3Zm-1 4h2v5l4 2-1 1.7-5-2.7V7Z',
    },
  ];
  readonly opciones = (this.ruta.routeConfig?.children ?? []).flatMap((ruta) => {
    if (!ruta.component || !ruta.path || typeof ruta.title !== 'string' || ruta.data?.['ocultarEnMenu'] === true) {
      return [];
    }

    const grupo: unknown = ruta.data?.['grupoMenu'];
    const etiqueta: unknown = ruta.data?.['etiquetaMenu'];
    return [
      {
        path: ruta.path,
        title: typeof etiqueta === 'string' ? etiqueta : ruta.title,
        grupo: typeof grupo === 'string' ? grupo : null,
      },
    ];
  });
  readonly opcionesDirectas = this.opciones.filter((opcion) => opcion.grupo === null);
  readonly grupos = Array.from(
    new Set(
      this.opciones
        .map((opcion) => opcion.grupo)
        .filter((grupo): grupo is string => grupo !== null),
    ),
  ).map((titulo) => ({
    titulo,
    opciones: this.opciones.filter((opcion) => opcion.grupo === titulo),
  }));
  readonly compacto = toSignal(
    inject(BreakpointObserver)
      .observe('(max-width: 700px)')
      .pipe(map((resultado) => resultado.matches)),
    { initialValue: false },
  );
  readonly menuAbierto = signal(false);

  esRutaExcepciones(): boolean {
    const path = this.ruta.firstChild?.snapshot.routeConfig?.path;
    return this.accionesExcepciones.some((accion) => accion.ruta === `/${path}`);
  }

  cerrarEnMovil(lateral: MatSidenav): void {
    if (this.compacto()) {
      void lateral.close();
    }
  }
}

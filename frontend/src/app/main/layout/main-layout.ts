import { BreakpointObserver } from '@angular/cdk/layout';
import { Component, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router } from '@angular/router';
import { MatSidenav } from '@angular/material/sidenav';
import { map } from 'rxjs';

import { AuthService } from '../core/auth/auth.service';

@Component({
  selector: 'app-main-layout',
  standalone: false,
  templateUrl: './main-layout.html',
  styleUrl: './main-layout.css',
})
export class MainLayout {

  readonly authService = inject(AuthService);

  readonly ruta = inject(ActivatedRoute);
  private readonly router = inject(Router);
  readonly opciones = (this.ruta.routeConfig?.children ?? []).flatMap((ruta) => {
    if (!ruta.component || !ruta.path || typeof ruta.title !== 'string' || ruta.data?.['documentacion']) {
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

  readonly opcionesDirectas = this.opciones.filter(
    (opcion) => opcion.grupo === null
  );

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

  abrirVista(documentacion: boolean): void {
    const guia = this.ruta.firstChild?.snapshot.data['guia'];
    if (typeof guia === 'string') {
      void this.router.navigate(documentacion ? ['/', guia, 'documentacion'] : ['/', guia]);
    }
  }

  cerrarEnMovil(lateral: MatSidenav): void {
    if (this.compacto()) {
      void lateral.close();
    }
  }
}
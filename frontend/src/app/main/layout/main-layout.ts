import { BreakpointObserver } from '@angular/cdk/layout';
import { Component, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router } from '@angular/router';
import { MatSidenav } from '@angular/material/sidenav';
import { map } from 'rxjs';

@Component({
  selector: 'app-main-layout',
  standalone: false,
  templateUrl: './main-layout.html',
  styleUrl: './main-layout.css',
})
export class MainLayout {
  readonly ruta = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly navegacion = toSignal(this.router.events);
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

  get rutaAutorizacion(): string | null {
    const destino: unknown = this.ruta.firstChild?.snapshot.routeConfig?.data?.['rutaAutorizacion'];
    return typeof destino === 'string' && destino.trim() !== '' ? destino : null;
  }

  get rutaCarga(): string | null {
    const destino: unknown = this.ruta.firstChild?.snapshot.routeConfig?.data?.['rutaCarga'];
    return typeof destino === 'string' && destino.trim() !== '' ? destino : null;
  }

  get autorizacionActiva(): boolean {
    this.navegacion();
    return this.rutaAutorizacion !== null && this.router.isActive(this.rutaAutorizacion, {
      paths: 'exact', queryParams: 'ignored', fragment: 'ignored', matrixParams: 'ignored',
    });
  }

  get cargaActiva(): boolean {
    this.navegacion();
    const destino = this.rutaCarga;
    return destino === null || this.router.isActive(destino, {
      paths: 'exact', queryParams: 'ignored', fragment: 'ignored', matrixParams: 'ignored',
    });
  }

  abrirAutorizacion(): void {
    const destino = this.rutaAutorizacion;
    if (destino) {
      void this.router.navigateByUrl(destino);
    }
  }

  abrirCarga(): void {
    const destino = this.rutaCarga;
    if (destino) {
      void this.router.navigateByUrl(destino);
    }
  }

  cerrarEnMovil(lateral: MatSidenav): void {
    if (this.compacto()) {
      void lateral.close();
    }
  }
}

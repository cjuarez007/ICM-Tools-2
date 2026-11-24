import { BreakpointObserver } from '@angular/cdk/layout';
import { Component, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
<<<<<<< HEAD
import { MatSidenav } from '@angular/material/sidenav';
import { ActivatedRoute } from '@angular/router';
=======
import { ActivatedRoute } from '@angular/router';
import { MatSidenav } from '@angular/material/sidenav';
>>>>>>> origin/main
import { map } from 'rxjs';

@Component({
  selector: 'app-main-layout',
  standalone: false,
  templateUrl: './main-layout.html',
  styleUrl: './main-layout.css',
})
export class MainLayout {
  readonly ruta = inject(ActivatedRoute);
  readonly opciones = (this.ruta.routeConfig?.children ?? []).flatMap((ruta) => {
    if (!ruta.component || !ruta.path || typeof ruta.title !== 'string') {
      return [];
    }

    const grupo: unknown = ruta.data?.['grupoMenu'];
    const etiqueta: unknown = ruta.data?.['etiquetaMenu'];
<<<<<<< HEAD
    return [{
      path: ruta.path,
      title: typeof etiqueta === 'string' ? etiqueta : ruta.title,
      grupo: typeof grupo === 'string' ? grupo : null,
    }];
  });
  readonly opcionesDirectas = this.opciones.filter((opcion) => opcion.grupo === null);
  readonly grupos = Array.from(
    new Set(this.opciones.map((opcion) => opcion.grupo).filter(
      (grupo): grupo is string => grupo !== null,
    )),
=======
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
>>>>>>> origin/main
  ).map((titulo) => ({
    titulo,
    opciones: this.opciones.filter((opcion) => opcion.grupo === titulo),
  }));
  readonly compacto = toSignal(
<<<<<<< HEAD
    inject(BreakpointObserver).observe('(max-width: 700px)').pipe(
      map((resultado) => resultado.matches),
    ),
=======
    inject(BreakpointObserver)
      .observe('(max-width: 700px)')
      .pipe(map((resultado) => resultado.matches)),
>>>>>>> origin/main
    { initialValue: false },
  );
  readonly menuAbierto = signal(false);

  cerrarEnMovil(lateral: MatSidenav): void {
    if (this.compacto()) {
      void lateral.close();
    }
  }
}

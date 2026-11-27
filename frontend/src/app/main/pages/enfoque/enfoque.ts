import { Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { of, switchMap } from 'rxjs';
import { SharedService } from '../../../shared/shared.service';
import { PanelCargaOption } from '../../components/panel-carga/panel-carga';

@Component({
  selector: 'app-enfoque',
  standalone: false,
  styleUrl: './enfoque.css',
  templateUrl: './enfoque.html',
})
export class Enfoque {
  private readonly shared = inject(SharedService);
  private readonly destroyRef = inject(DestroyRef);

  readonly cargando = signal(false);
  readonly mensaje = signal('');
  readonly error = signal(false);
  readonly detalles = signal('');
  readonly mostrarProgreso = signal(false);
  readonly progreso = signal(0);
  readonly estadoProgreso = signal('');
  readonly sociedades = signal<PanelCargaOption[]>([]);
  readonly divisiones = signal<PanelCargaOption[]>([]);

  constructor() {
    this.cargarSociedades();
  }

  /** Llena el combo Sociedad desde ICM (equivalente al loadSocieties del legado). */
  private cargarSociedades(): void {
    this.shared.loadSocieties()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (opciones) => {
          this.sociedades.set(
            opciones.map((opcion) => ({ value: opcion.value, label: opcion.text })),
          );
        },
        error: () => this.sociedades.set([]),
      });
  }

  /** Llena el combo División de Personal según la sociedad elegida. */
  cambioSociedad(sociedad: string | number | null): void {
    this.divisiones.set([]);
    if (sociedad === null || sociedad === '') {
      return;
    }
    this.shared.loadPersonnelDivisions(String(sociedad))
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (respuesta) => {
          this.divisiones.set(
            (respuesta.l ?? []).map((division) => ({
              value: division.PersonnelDivisionValue,
              label: division.PersonnelDivisionName,
            })),
          );
        },
        error: () => this.divisiones.set([]),
      });
  }

  limpiarResultado(): void {
    this.mensaje.set('');
    this.detalles.set('');
    this.error.set(false);
    if (!this.cargando()) {
      this.mostrarProgreso.set(false);
      this.setLoadingBar('', 0);
    }
  }

  /** Actualiza la barra de progreso (equivalente al setLoadingBar del legado). */
  private setLoadingBar(estado: string, valor: number): void {
    this.estadoProgreso.set(estado);
    this.progreso.set(valor);
  }

  subirArchivo(archivo: File): void {
    if (this.cargando()) {
      return;
    }

    this.cargando.set(true);
    this.limpiarResultado();
    this.mostrarProgreso.set(true);
    this.setLoadingBar('Subiendo archivo...', 10);
    const extension = archivo.name.substring(archivo.name.lastIndexOf('.')).toLowerCase();
    const file = { FileType: 'Enfoque', Extension: extension };
    this.shared.uploadFile(archivo, 'Enfoque')
      .pipe(
        switchMap((respuesta) => {
          if (respuesta.d === true) {
            this.setLoadingBar('Verificando archivo...', 25);
            return this.shared.checkFileExists(file);
          }
          return of(respuesta);
        }),
        switchMap((respuesta) => {
          if (respuesta.d === true) {
            this.setLoadingBar('Validando formato de Excel', 50);
            return this.shared.validateExcel({
              ...file,
              columns: ['IDStore', 'Date', 'Value'],
              types: ['String', 'Date', 'String'],
              nulleable_columns: [],
              LogPage: 'Enfoque',
              LogType: 'Validar',
              LogBody: '',
            });
          }
          return of(respuesta);
        }),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (respuesta) => {
          this.cargando.set(false);
          if (respuesta.d === true) {
            this.setLoadingBar('¡Completado!', 100);
            this.mensaje.set('Archivo subido y validado correctamente. La importación a la base de datos aún está pendiente.');
          } else {
            this.error.set(true);
            this.mensaje.set(respuesta.m || 'No se pudo validar el archivo.');
            if (typeof respuesta.d === 'string') {
              this.detalles.set(respuesta.d);
            }
          }
        },
        error: () => {
          this.cargando.set(false);
          this.error.set(true);
          this.mensaje.set('No se pudo subir o validar el archivo. Verifica que el backend esté disponible.');
        },
      });
  }
}

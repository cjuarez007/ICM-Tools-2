import { Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { HttpErrorResponse } from '@angular/common/http';
import { map, of, switchMap } from 'rxjs';
import { SharedService } from '../../../shared/shared.service';
import { PanelCargaOption } from '../../components/panel-carga/panel-carga';

@Component({
  selector: 'app-exceptions-upload',
  standalone: false,
  styleUrl: './exceptions-upload.css',
  templateUrl: './exceptions-upload.html',
})
export class ExceptionsUpload {
  readonly etiquetaSociedad = 'Sociedad';
  readonly etiquetaDivision = 'División de Personal';
  readonly etiquetaArchivo = 'Archivo de Excepciones';
  readonly etiquetaTercerFiltro = 'Periodo';
  readonly tercerFiltroOpciones = [];

  
  private readonly shared = inject(SharedService);
  private readonly destroyRef = inject(DestroyRef);

  readonly cargando = signal(false);
  readonly mensaje = signal('');
  readonly error = signal(false);
  readonly detalles = signal('');
  readonly archivoResultado = signal('');
  readonly mostrarProgreso = signal(false);
  readonly progreso = signal(0);
  readonly estadoProgreso = signal('');
  readonly sociedades = signal<PanelCargaOption[]>([]);
  readonly divisiones = signal<PanelCargaOption[]>([]);
  private sociedad: string | number | null = null;
  private division: string | number | null = null;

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
    this.sociedad = sociedad;
    this.division = null;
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

  cambioDivision(division: string | number | null): void {
    this.division = division;
  }

  limpiarResultado(): void {
    this.mensaje.set('');
    this.detalles.set('');
    this.archivoResultado.set('');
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
    const importRequest = {
      ...file,
      Society: this.sociedad == null ? '' : String(this.sociedad),
      PersonnelDivision: this.division == null ? '' : String(this.division),
    };
    let importacionEnviada = false;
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
        switchMap((respuesta) => {
          if (respuesta.d !== true) {
            return of({ tipo: 'validacion' as const, respuesta });
          }
          this.setLoadingBar('Preparando importación...', 70);
          return this.shared.getExcepcionesCsrfToken().pipe(
            switchMap(({ token }) => {
              this.setLoadingBar('Importando a la base de datos...', 85);
              importacionEnviada = true;
              return this.shared.importarExcepciones(importRequest, token);
            }),
            map((resultado) => ({ tipo: 'importacion' as const, respuesta: resultado })),
          );
        }),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: ({ tipo, respuesta }) => {
          this.cargando.set(false);
          if (tipo === 'validacion') {
            this.error.set(true);
            this.mensaje.set(
              ('m' in respuesta && typeof respuesta.m === 'string' && respuesta.m) ||
                'No se pudo validar el archivo.',
            );
            if (typeof respuesta.d === 'string') {
              this.detalles.set(respuesta.d);
            }
            return;
          }
          this.archivoResultado.set(respuesta.f || '');
          if (respuesta.d === 1 || respuesta.d === 2) {
            this.setLoadingBar(respuesta.d === 2 ? '¡Carga parcial completada!' : '¡Completado!', 100);
            this.mensaje.set(respuesta.r || (respuesta.d === 2
              ? 'La importación se completó parcialmente.'
              : 'La importación se completó correctamente.'));
            return;
          }
          this.error.set(true);
          this.setLoadingBar('No se completó la importación', 100);
          this.mensaje.set(respuesta.r || respuesta.m || 'No se importaron registros.');
        },
        error: (error: unknown) => {
          this.cargando.set(false);
          this.error.set(true);
          if (error instanceof HttpErrorResponse && error.status === 400 &&
              error.error === 'Session Expired or User Not Authenticated') {
            this.mensaje.set('La sesión no está autenticada. Inicia sesión o configura el usuario de desarrollo.');
          } else if (error instanceof HttpErrorResponse && error.status === 400 &&
              error.error === 'Token de Seguridad Inválido') {
            this.mensaje.set('El token de seguridad no es válido. Vuelve a intentar la operación.');
          } else if (importacionEnviada) {
            this.mensaje.set('No se pudo confirmar el resultado de la importación. Verifica los datos antes de reintentar.');
          } else {
            this.mensaje.set('No se pudo subir o validar el archivo. Verifica que el backend esté disponible.');
          }
        },
      });
  }

  async descargarResultado(): Promise<void> {
    try {
      await this.shared.downloadAndDeleteFile(this.archivoResultado());
      this.archivoResultado.set('');
    } catch {
      this.error.set(true);
      this.mensaje.set('No se pudo descargar el archivo de registros inválidos.');
    }
  }
}

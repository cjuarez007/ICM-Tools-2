import { afterRenderEffect, Component, DestroyRef, ElementRef, inject, signal, viewChild } from '@angular/core';
import type { Api } from 'datatables.net';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { HttpErrorResponse } from '@angular/common/http';
import { map, of, switchMap } from 'rxjs';
import { SharedService } from '../../../shared/shared.service';
import type { ImportResponse } from '../../../shared/shared.models';
import { FileDownloadService } from '../../../shared/file-download/file-download.service';
import { FileDeleteService } from '../../../shared/file-delete/file-delete.service';
import { FormStatusService } from '../../../shared/form-status/form-status.service';
import { SuccessTableService } from '../../../shared/success-table/success-table.service';
import { EnfoqueService } from './enfoque.service';

@Component({
  selector: 'app-enfoque',
  standalone: false,
  providers: [SharedService, EnfoqueService, FileDownloadService, FileDeleteService, FormStatusService],
  styleUrl: './enfoque.css',
  templateUrl: './enfoque.html',
})
export class Enfoque {
  private readonly shared = inject(SharedService);
  private readonly enfoque = inject(EnfoqueService);
  private readonly download = inject(FileDownloadService);
  private readonly tables = inject(SuccessTableService);
  private readonly destroyRef = inject(DestroyRef);

  readonly cargando = signal(false);
  readonly estado = toSignal(this.shared.formState$, { requireSync: true });
  readonly archivoResultado = signal('');
  readonly registros = signal<ImportResponse['registros']>(undefined);
  readonly estadoProgreso = signal('');
  protected sociedad: string | number | null = null;
  protected division: string | number | null = null;
  private readonly tablaResultado = viewChild<ElementRef<HTMLTableElement>>('tablaResultado');

  constructor() {
    afterRenderEffect((onCleanup) => {
      const tabla = this.tablaResultado()?.nativeElement;
      const mensaje = this.estado().message;
      if (!tabla || !mensaje) return;
      let activa = true;
      let api: Api | undefined;
      onCleanup(() => {
        activa = false;
        api?.destroy();
      });
      const exito = this.estado().status === 'success';
      void this.tables.activateReport(tabla, exito ? 'Confirmación de Enfoque' : 'Problemas de Enfoque', exito, () => activa)
        .then(resultado => { if (activa) api = resultado; else resultado?.destroy(); });
    });
  }

  limpiarResultado(): void {
    this.registros.set(undefined);
    this.archivoResultado.set('');
    this.shared.setFormStatus('newfile');
    this.estadoProgreso.set('');
  }

  /** Actualiza la barra de progreso (equivalente al setLoadingBar del legado). */
  private setLoadingBar(estado: string, progress: number): void {
    this.estadoProgreso.set(estado);
    this.shared.setFormStatus('processing', { progress });
  }

  subirArchivo(archivo: File): void {
    if (this.cargando()) {
      return;
    }

    this.cargando.set(true);
    this.limpiarResultado();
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
          return this.enfoque.getCsrfToken().pipe(
            switchMap(({ token }) => {
              this.setLoadingBar('Importando a la base de datos...', 85);
              importacionEnviada = true;
              return this.enfoque.importar(importRequest, token);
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
            const resumen = respuesta.m || 'No se pudo validar el archivo.';
            this.shared.setFormStatus('error', {
              message: typeof respuesta.d === 'string' ? `${resumen}<br>${respuesta.d}` : resumen,
            });
            return;
          }
          this.archivoResultado.set(respuesta.f || '');
          if (respuesta.d === 1 || respuesta.d === 2) {
            this.estadoProgreso.set(respuesta.d === 2 ? '¡Carga parcial completada!' : '¡Completado!');
            this.shared.setFormStatus(respuesta.d === 2 ? 'partial' : 'success', {
              message: respuesta.r || (respuesta.d === 2
              ? 'La importación se completó parcialmente.'
              : 'La importación se completó correctamente.'),
            });
            return;
          }
          this.registros.set(respuesta.registros);
          this.estadoProgreso.set('No se completó la importación');
          this.shared.setFormStatus('error', { progress: 100, message: respuesta.r || respuesta.m || 'No se importaron registros.' });
        },
        error: (error: unknown) => {
          this.cargando.set(false);
          let message: string;
          if (error instanceof HttpErrorResponse && error.status === 400 &&
              error.error === 'Session Expired or User Not Authenticated') {
            message = 'La sesión no está autenticada. Inicia sesión o configura el usuario de desarrollo.';
          } else if (error instanceof HttpErrorResponse && error.status === 400 &&
              error.error === 'Token de Seguridad Inválido') {
            message = 'El token de seguridad no es válido. Vuelve a intentar la operación.';
          } else if (importacionEnviada) {
            message = 'No se pudo confirmar el resultado de la importación. Verifica los datos antes de reintentar.';
          } else {
            message = 'No se pudo subir o validar el archivo. Verifica que el backend esté disponible.';
          }
          this.shared.setFormStatus('error', { message });
        },
      });
  }

  async descargarResultado(): Promise<void> {
    try {
      await this.download.downloadAndDeleteFile(this.archivoResultado(), path =>
        this.shared.deleteFile(path).pipe(map(response => {
          if (!response.d) throw new Error('El servidor no pudo eliminar el archivo.');
        })));
      this.archivoResultado.set('');
    } catch {
      this.registros.set(undefined);
      this.shared.setFormStatus('error', { message: 'No se pudo descargar el archivo de registros inválidos.' });
    }
  }
}

import { afterRenderEffect, Component, DestroyRef, ElementRef, inject, signal, ViewChild, viewChild } from '@angular/core';
import type { Api } from 'datatables.net';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { HttpErrorResponse } from '@angular/common/http';
import { map, of, switchMap } from 'rxjs';
import { SharedService } from '../../../shared/shared.service';
import type { ImportResponse } from '../../../shared/shared.models';
import { FileDownloadService } from '../../../shared/file-download/file-download.service';
import { FileDeleteService } from '../../../shared/file-delete/file-delete.service';
import { FormStatusService } from '../../../shared/form-status/form-status.service';
import { SuccessTableService } from '../../../shared/success-table/success-table.service';
import { EnfoqueService } from './enfoque.service';
import { PanelCarga } from '../../components/panel-carga/panel-carga';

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
  readonly formStatus = inject(FormStatusService);
  readonly mensaje = signal('');
  @ViewChild(PanelCarga) set panelCarga(panel: PanelCarga | undefined) {
    this.formStatus.setFormTarget(panel);
  }
  readonly archivoResultado = signal('');
  readonly registros = signal<ImportResponse['registros']>(undefined);
  protected sociedad: string | number | null = null;
  protected division: string | number | null = null;
  private readonly tablaResultado = viewChild<ElementRef<HTMLTableElement>>('tablaResultado');

  constructor() {
    afterRenderEffect((onCleanup) => {
      const tabla = this.tablaResultado()?.nativeElement;
      const estado = this.formStatus.status();
      if (!tabla || (estado !== 'error' && estado !== 'success')) return;
      let activa = true;
      let api: Api | undefined;
      onCleanup(() => {
        activa = false;
        api?.destroy();
      });
      const resultado = estado === 'success'
        ? this.tables.activateSuccess(tabla, 'Confirmación de Enfoque')
        : this.tables.activateTable(tabla, 'Problemas de Enfoque');
      void resultado.then(resultado => { if (activa) api = resultado; else resultado.destroy(); });
    });
  }

  limpiarResultado(): void {
    this.registros.set(undefined);
    this.archivoResultado.set('');
    this.formStatus.setFormStatus('newfile');
    this.mensaje.set('');
  }

  /** Actualiza la barra de progreso (equivalente al setLoadingBar del legado). */
  private setLoadingBar(estado: string, progress: number): void {
    this.formStatus.setLoadingBar(estado, progress);
  }

  subirArchivo(archivo: File): void {
    if (this.cargando()) {
      return;
    }

    this.cargando.set(true);
    this.limpiarResultado();
    this.formStatus.setFormStatus('processing');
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
            this.mostrarError(typeof respuesta.d === 'string' ? `${resumen}<br>${respuesta.d}` : resumen);
            return;
          }
          this.archivoResultado.set(respuesta.f || '');
          if (respuesta.d === 1 || respuesta.d === 2) {
            this.setLoadingBar(respuesta.d === 2 ? '¡Carga parcial completada!' : '¡Completado!', 100);
            this.mensaje.set(respuesta.r || (respuesta.d === 2
              ? 'La importación se completó parcialmente.'
              : 'La importación se completó correctamente.'));
            this.formStatus.setFormStatus(respuesta.d === 2 ? 'partial' : 'success');
            return;
          }
          this.registros.set(respuesta.registros);
          this.setLoadingBar('No se completó la importación', 100);
          this.mostrarError(respuesta.r || respuesta.m || 'No se importaron registros.');
        },
        error: (error: unknown) => {
          this.cargando.set(false);
          let message: string;
          if (error instanceof HttpErrorResponse && error.status === 401) {
            message = 'La sesión no está autenticada. Inicia sesión antes de importar.';
          } else if (error instanceof HttpErrorResponse && error.status === 400 &&
              error.error === 'Token de Seguridad Inválido') {
            message = 'El token de seguridad no es válido. Vuelve a intentar la operación.';
          } else if (importacionEnviada) {
            message = 'No se pudo confirmar el resultado de la importación. Verifica los datos antes de reintentar.';
          } else {
            message = 'No se pudo subir o validar el archivo. Verifica que el backend esté disponible.';
          }
          this.mostrarError(message);
        },
      });
  }

  private mostrarError(message: string): void {
    this.formStatus.setFormStatus('error');
    this.formStatus.setErrorMessage(message);
  }

  async descargarResultado(): Promise<void> {
    try {
      await this.download.downloadAndDeleteFile(this.archivoResultado());
      this.archivoResultado.set('');
    } catch {
      this.registros.set(undefined);
      this.mostrarError('No se pudo descargar el archivo de registros inválidos.');
    }
  }
}

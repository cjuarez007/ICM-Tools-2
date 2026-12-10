import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectorRef, Component, DestroyRef, ElementRef, inject, OnInit, ViewChild } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Router } from '@angular/router';
import { finalize, firstValueFrom } from 'rxjs';
import type { Api } from 'datatables.net';
import { FormStatusService } from '../../../shared/form-status/form-status.service';
import { ExcelValidationService } from '../../../shared/excel-validation/excel-validation.service';
import { FileCheckService } from '../../../shared/file-check/file-check.service';
import { FileDeleteService } from '../../../shared/file-delete/file-delete.service';
import { FileDownloadService } from '../../../shared/file-download/file-download.service';
import { InsertDataCompletionService } from '../../../shared/insert-data-completion/insert-data-completion.service';
import { InsertDataErrorService } from '../../../shared/insert-data-error/insert-data-error.service';
import { InsertDataSuccessService } from '../../../shared/insert-data-success/insert-data-success.service';
import { SuccessTableService } from '../../../shared/success-table/success-table.service';
import { FileCheckRequest, ImportResponse, ValidateExcelRequest } from '../../../shared/shared.models';
import { SharedService } from '../../../shared/shared.service';
import { PanelCarga } from '../../components/panel-carga/panel-carga';
import { TiendasGanadorasService } from './tiendas-ganadoras.service';

@Component({
  selector: 'app-tiendas-ganadoras',
  standalone: false,
  templateUrl: './tiendas-ganadoras.html',
  providers: [
    TiendasGanadorasService, FormStatusService, ExcelValidationService, FileCheckService, FileDeleteService, FileDownloadService,
    InsertDataCompletionService, InsertDataErrorService, InsertDataSuccessService,
  ],
})
export class TiendasGanadoras implements OnInit {
  readonly pageConfig = {
    FileType: 'TiendasGanadoras',
    maxFileSize: 100 * 1024 * 1024,
    columns: ['PLAZA', 'TIENDA', 'CONCURSO'],
    types: ['String', 'String', 'String'],
    LogPage: 'Tiendas Ganadoras',
    LogType: 'Validacion',
    LogBody: 'Inicia validación para carga de Tiendas Ganadoras',
  };

  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  private readonly changeDetector = inject(ChangeDetectorRef);
  private readonly host = inject(ElementRef<HTMLElement>);
  private readonly fileCheck = inject(FileCheckService);
  private readonly completion = inject(InsertDataCompletionService);
  private readonly insertError = inject(InsertDataErrorService);
  private readonly tables = inject(SuccessTableService);
  private readonly shared = inject(SharedService);
  private readonly tiendasGanadoras = inject(TiendasGanadorasService);
  readonly formStatus = inject(FormStatusService);
  readonly insertSuccess = inject(InsertDataSuccessService);

  @ViewChild(PanelCarga) set panelCarga(panel: PanelCarga | undefined) {
    this.formStatus.setFormTarget(panel);
  }

  cargandoArchivo = false;
  mensajeCarga = '';
  mensajeAcceso = '';
  accesoPermitido = false;
  private loginPage = '/login';
  private uploadedFile: File | null = null;
  importando = false;
  private tableApi?: Api;

  constructor() {
    this.destroyRef.onDestroy(() => this.destroyTable());
  }

  ngOnInit(): void {
    this.tiendasGanadoras.checkAccess()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (response) => {
          this.loginPage = response.loginPage;
          this.accesoPermitido = true;
          this.changeDetector.markForCheck();
        },
        error: (error: HttpErrorResponse) => {
          if (error.status === 401 && typeof error.error?.loginPage === 'string') {
            void this.router.navigateByUrl(error.error.loginPage);
          } else {
            this.mensajeAcceso = error.status === 0 || error.status === 404 || error.status >= 502
              ? 'No se pudo conectar con el servicio de acceso. Verifique que Spring Boot este ejecutandose y reinicie Angular para cargar el proxy.'
              : 'No se pudo verificar el acceso a Tiendas Ganadoras. Revise el error en el backend; puede haber fallado el registro de acceso.';
          }
          this.changeDetector.markForCheck();
        },
      });
  }

  subirArchivo(archivo: File): void {
    this.uploadedFile = null;
    this.destroyTable();
    if (this.formStatus.status() && this.formStatus.status() !== 'processing') {
      this.formStatus.setFormStatus('newfile');
    }
    this.cargandoArchivo = true;
    this.mensajeCarga = '';

    this.tiendasGanadoras.uploadFile(archivo)
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => {
          this.cargandoArchivo = false;
          this.changeDetector.markForCheck();
        }),
      )
      .subscribe({
        next: (response) => {
          if (response.d === true) {
            this.uploadedFile = archivo;
          } else {
            this.mensajeCarga = response.r || 'No se pudo completar la carga del archivo. Intente nuevamente.';
          }
          this.changeDetector.markForCheck();
        },
        error: (error: HttpErrorResponse) => {
          if (error.status === 401) {
            this.mensajeCarga = 'Debe iniciar sesion para cargar el archivo.';
            void this.router.navigateByUrl(this.loginPage);
          } else {
            this.mensajeCarga = 'No se pudo completar la carga del archivo. Intente nuevamente.';
          }
        },
      });
  }

  async checkExcelFileTG(archivo: File): Promise<void> {
    if (this.importando || this.cargandoArchivo) {
      return;
    }
    if (archivo !== this.uploadedFile) {
      this.mensajeCarga = 'Debe cargar correctamente el archivo antes de iniciar la importación.';
      return;
    }
    const extension = archivo.name.slice(archivo.name.lastIndexOf('.')).toLowerCase();
    const request: FileCheckRequest = { FileType: this.pageConfig.FileType, Extension: extension };
    const config: ValidateExcelRequest = {
      ...request,
      columns: this.pageConfig.columns,
      types: this.pageConfig.types,
      LogPage: this.pageConfig.LogPage,
      LogType: this.pageConfig.LogType,
      LogBody: this.pageConfig.LogBody,
    };
    this.importando = true;
    this.mensajeCarga = '';
    this.destroyTable();
    this.formStatus.setFormStatus('processing');
    try {
      const validation = await firstValueFrom(this.fileCheck.checkFileExists(config));
      if (this.destroyRef.destroyed) {
        this.shared.setCourseFlag(false);
        return;
      }
      if (validation.d !== true) {
        await this.activateTable('error');
        return;
      }
      await this.insertDataTiendasGanadoras(request);
    } catch (error: unknown) {
      console.error('Error durante la importación de Tiendas Ganadoras:', error);
      if (!this.destroyRef.destroyed) {
        this.mensajeCarga = 'No se pudo completar el proceso de importación. Revise el resultado e intente nuevamente.';
      }
    } finally {
      this.importando = false;
      if (!this.destroyRef.destroyed) {
        this.changeDetector.markForCheck();
      }
    }
  }

  private async insertDataTiendasGanadoras(request: FileCheckRequest): Promise<void> {
    this.formStatus.setLoadingBar('Insertando datos...', 75);
    let response: ImportResponse;
    try {
      response = await firstValueFrom(this.tiendasGanadoras.insertData(request));
    } catch (error: unknown) {
      this.uploadedFile = null;
      if (!this.destroyRef.destroyed) {
        this.insertError.insertDataOnError(error);
      }
      try {
        await firstValueFrom(this.completion.insertDataOnComplete(request));
      } catch (cleanupError: unknown) {
        console.error('Error al eliminar el archivo cargado:', cleanupError);
      }
      throw error;
    }

    this.uploadedFile = null;
    const completion = firstValueFrom(this.completion.insertDataOnComplete(request))
      .then(() => ({ ok: true as const }), (error: unknown) => ({ ok: false as const, error }));
    if (this.destroyRef.destroyed) {
      const result = await completion;
      if (!result.ok) {
        throw result.error;
      }
      return;
    }
    try {
      await this.insertSuccess.insertDataOnSuccess(response, {
        logPage: 'Tiendas Ganadoras',
        uploadData: () => this.tiendasGanadoras.uploadData(),
        activateSuccess: () => this.activateTable('success'),
        activateTable: () => this.activateTable('error'),
      });
    } finally {
      const result = await completion;
      if (!result.ok) {
        throw result.error;
      }
    }
  }

  private async activateTable(type: 'success' | 'error'): Promise<void> {
    if (this.destroyRef.destroyed) {
      return;
    }
    this.destroyTable();
    this.changeDetector.detectChanges();
    const section = this.host.nativeElement.querySelector(
      '[aria-label="Errores de importación"], [aria-label="Resultado de importación"], [aria-label="Resultado parcial de importación"]',
    );
    const table = section?.querySelector('table');
    if (table) {
      const api = type === 'success'
        ? await this.tables.activateSuccess(table)
        : await this.tables.activateTable(table);
      if (this.destroyRef.destroyed || !table.isConnected) {
        api.destroy();
      } else {
        this.tableApi = api;
      }
    }
  }

  private destroyTable(): void {
    this.tableApi?.destroy();
    this.tableApi = undefined;
  }
}

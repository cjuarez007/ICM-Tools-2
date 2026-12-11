import { ChangeDetectorRef, Component, DestroyRef, ElementRef, inject, OnInit, ViewChild } from '@angular/core';
import { FileUploadService } from '../../../shared/file/file-upload.service';
import type { Api } from 'datatables.net';
import { FormStatusService } from '../../../shared/form-status/form-status.service';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { EMPTY, catchError, finalize, switchMap, tap, throwError , of} from 'rxjs';
import { HttpErrorResponse } from '@angular/common/http';
import { Router } from '@angular/router';
import { FileChecService } from '../../../shared/file/filechec.service';
import { SuccessTableService } from '../../../shared/success-table/success-table.service';
import { PanelCarga } from '../../components/panel-carga/panel-carga';
import { SharedService } from '../../../shared/shared.service';
import { InsertDataErrorService } from '../../../shared/insert-data-error/insert-data-error.service';
import { InsertDataCompletionService } from '../../../shared/insert-data-completion/insert-data-completion.service';
import { InsertDataSuccessService } from '../../../shared/insert-data-success/insert-data-success.service';
import {  ImportResponse } from '../../../shared/shared.models';
import { FileDeleteService } from '../../../shared/file-delete/file-delete.service';
import { FileDownloadService } from '../../../shared/file-download/file-download.service';



@Component({
  selector: 'app-mttv-entrada',
  standalone: false,
  styleUrl: './mttv-entrada.css',
  templateUrl: './mttv-entrada.html',
  providers: [
  FormStatusService,
  FileChecService,
  InsertDataErrorService,
  InsertDataCompletionService,
  InsertDataSuccessService,
  FileDeleteService,
  FileDownloadService
],
})
export class MttvEntrada {

  private readonly fileUploadService = inject(FileUploadService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly changeDetector = inject(ChangeDetectorRef);
  private readonly router = inject(Router);
  private readonly host = inject(ElementRef<HTMLElement>);
  private readonly fileCheckService = inject(FileChecService);
  private readonly successTableService = inject(SuccessTableService);
  private readonly shared = inject(SharedService);
  private readonly formStatus = inject(FormStatusService);
  private readonly tables = inject(SuccessTableService);
  private readonly insertError = inject(InsertDataErrorService);
  private readonly completion = inject(InsertDataCompletionService);
  readonly insertSuccess = inject(InsertDataSuccessService);
  





  cargandoArchivo = false;
  mensajeCarga = '';
  mensajeAcceso = '';
  accesoPermitido = false; 
  private loginPage = '/login';
  private uploadedFile: File | null = null;
  importando = false;
  private tableApi?: Api;

private tableInstance?: Api;

@ViewChild('tableApi')
private tableElement!: ElementRef<HTMLTableElement>;

@ViewChild(PanelCarga)
set panelCarga(panel: PanelCarga | undefined) {
  this.formStatus.setFormTarget(panel);
}

  constructor( ) {
    
    this.destroyRef.onDestroy(() => this.destroyTable());
    
  }



  subirArchivo(file: File): void {
    this.uploadedFile = null;
    this.destroyTable();
    if (this.formStatus.status() && this.formStatus.status() !== 'processing') {
      this.formStatus.setFormStatus('newfile');
    }
    this.cargandoArchivo = true;
    this.mensajeCarga = '';

    this.fileUploadService.uploadFile('mttventrada', file)
     .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => {
          this.cargandoArchivo = false;
          this.changeDetector.markForCheck();
        }),
      )
      .subscribe({
         next: response => {
          if (response.d) {
            this.uploadedFile = file;
          } else {
            this.mensajeCarga = response.r || 'No se pudo completar la carga del archivo. Intente nuevamente.';
          }
          this.changeDetector.markForCheck();
        },
        error: (error: HttpErrorResponse) => {
        if (error.status === 401) {
          this.mensajeCarga = 'Su sesión ha expirado. Inicie sesión nuevamente.';
          void this.router.navigateByUrl('/login');
        } else if (error.status === 403) {
          this.mensajeCarga = 'No tiene autorización para realizar esta operación.';
        } else {
          this.mensajeCarga = 'No se pudo completar la carga del archivo. Intente nuevamente.';
        }
      }
    });
} 

checkExcelFileTG(): void {
  const operation = 'mttventrada';

  this.shared.setCourseFlag(true);
  this.formStatus.setLoadingBar('Verificando archivo...', 10);

  this.fileCheckService.checkFileExists(operation)
    .pipe(
      catchError((error: unknown) => {
        this.formStatus.setFormStatus('error');
        this.formStatus.setErrorMessage(
          'Error de comunicación (checkexists).'
        );
        this.formStatus.setErrorDetail(
          'No se pudo verificar la existencia del archivo.'
        );

        return throwError(() => error);
      }),

      switchMap((response) => {
        if (response.d !== true) {
          this.shared.setCourseFlag(false);
          this.formStatus.setFormStatus('error');
          this.formStatus.setErrorMessage(
            typeof response.d === 'string'
              ? response.d
              : 'No se pudo verificar el archivo.'
          );
          this.formStatus.setErrorDetail(response.r ?? '');

          void this.activateTable('error');

          return EMPTY;
        }
        this.formStatus.setFormStatus('processing');
          this.formStatus.setLoadingBar('Iniciando importación', 20);
        this.formStatus.setLoadingBar('Validando formato de archivo', 25);
        if (this.destroyRef.destroyed) {
        this.shared.setCourseFlag(false);
        return EMPTY;
      }
        this.formStatus.setFormStatus('processing');
        this.formStatus.setLoadingBar('Validando archivo...', 50);

        return this.fileCheckService.validateFile(operation).pipe(
          catchError((error: unknown) => {
            this.uploadedFile = null;
            this.shared.setCourseFlag(false);
            this.formStatus.setFormStatus('error');
            this.formStatus.setErrorMessage(
              'Error de comunicación (validate).'
            );
            this.formStatus.setErrorDetail(
              'No se pudo realizar la validación del archivo.'
            );
            if (!this.destroyRef.destroyed) {
        this.mensajeCarga = 'No se pudo completar el proceso de importación. Revise el resultado e intente nuevamente.';
              this.insertError.insertDataOnError(error);
    
      }

            return throwError(() => error);
          })
        );
      }),

      finalize(() => this.shared.setCourseFlag(false))
    )
    .subscribe({
      next :async  (response) => {
        if (response.d !== true) {
          this.formStatus.setFormStatus('error');
          this.formStatus.setErrorMessage(
            typeof response.r === 'string'
              ? response.r
              : 'La validación del archivo falló.'
          );
          //this.formStatus.setErrorDetail(response.r ?? '');

          void this.activateTable('error');

          return;
        }
          
    this.formStatus.setLoadingBar('Iniciando importación...', 50);
    this.formStatus.setLoadingBar('Insertando datos...', 65);
    this.formStatus.setLoadingBar('Insertando datos...', 75);

let responseI: ImportResponse = {
  d: response.s ?? 0,
  r: response.r,
  f:response.f
};        
console.log(responseI);
await this.insertSuccess.insertDataOnSuccess(responseI, {
          logPage: 'MTTV Entrada',
          uploadData: () => of({} as ImportResponse),
          activateSuccess: () => this.activateTable('success'),
          activateTable: () => this.activateTable('error'),
        });
  },

  error: (error: HttpErrorResponse) => {
    if (error.status === 401) {
      void this.router.navigateByUrl('/login');
    }
  }
});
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


/*
checkExcelFileTG(): void {
  this.shared.setCourseFlag(true);
  this.formStatus.setLoadingBar('Verificando archivo...', 10);

  this.fileCheckService.checkFileExists('mttventrada').
   pipe(
      takeUntilDestroyed(this.destroyRef),
    ).subscribe({
    next: (response) => {
      this.shared.setCourseFlag(false);
      if (!response.d) {
        this.formStatus.setFormStatus('error');
        typeof response.d === 'string' ? response.d : 'No se pudo verificar el archivo.';
        return;
      }
      console.log("Archivo encontrado en servidor");

    },
    error: () => {
      this.shared.setCourseFlag(false);
      this.formStatus.setFormStatus('error');
      this.formStatus.setErrorMessage(
        'Error de comunicación (checkexists).'
      );
      this.formStatus.setErrorDetail(
        'No se pudo cargar el documento porque no existe en la carpeta del servidor. Vuelva a intentar la carga.'
      );
    }
  });
}

async checkExcelFileTG(archivo: File): Promise<void> {
  const extension = archivo.name
    .slice(archivo.name.lastIndexOf('.'))
    .toLowerCase();

  const request: FileCheckRequest = {
    FileType: 'MTTVEntrada',
    Extension: extension
  };
    this.importando = true;
    this.mensajeCarga = '';
    this.destroyTable();
    this.formStatus.setFormStatus('processing');

  try {
    const response = await firstValueFrom(
      this.fileCheckService.checkFileExists(request)
    );

    if (this.destroyRef.destroyed) {
      return;
    }

    if (response.d !== true) {
      this.tableInstance = await this.successTableService.activateTable(
        this.tableElement.nativeElement
      );
      return;
    }

    // El archivo existe.
    // Continuar con el siguiente paso de importación.

  } catch (error: unknown) {
    if (this.destroyRef.destroyed) {
      return;
    }

    // FileCheckService gestiona los estados generales de error.
  }
}
*/
   private destroyTable(): void {
  this.tableInstance?.destroy();
  this.tableInstance = undefined;
}
}
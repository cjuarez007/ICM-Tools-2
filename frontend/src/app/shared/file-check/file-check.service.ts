import { Injectable } from '@angular/core';
import { catchError, defer, Observable, of, switchMap, tap, throwError } from 'rxjs';
import { ExcelValidationCallbacks, ExcelValidationService } from '../excel-validation/excel-validation.service';
import { FormStatusService } from '../form-status/form-status.service';
import { FileCheckResponse, ValidateExcelRequest, ValidateExcelResponse } from '../shared.models';
import { SharedService } from '../shared.service';

/**
 * Verifica el archivo y ejecuta la validación antes de continuar la importación.
 * Debe proveerse junto a FormStatusService y ExcelValidationService por pantalla.
 */
@Injectable()
export class FileCheckService {
  constructor(
    private readonly shared: SharedService,
    private readonly formStatus: FormStatusService,
    private readonly validation: ExcelValidationService,
  ) {}

  checkFileExists(
    config: ValidateExcelRequest,
    callbacks: ExcelValidationCallbacks = {},
  ): Observable<FileCheckResponse | ValidateExcelResponse> {
    return defer(() => {
      this.shared.setCourseFlag(true);
      this.formStatus.setLoadingBar('Verificando archivo...', 10);
      return this.shared.checkFileExists({ FileType: config.FileType, Extension: config.Extension }).pipe(
        catchError((error: unknown) => {
          this.shared.setCourseFlag(false);
          this.formStatus.setFormStatus('error');
          this.formStatus.setErrorMessage('Error de comunicación (checkexists).');
          this.formStatus.setErrorDetail(
            'No se pudo cargar el documento porque no existe en la carpeta del servidor. Vuelva a intentar la carga.',
          );
          return throwError(() => error);
        }),
        switchMap((response) => {
          if (response.d !== true) {
            this.shared.setCourseFlag(false);
            this.formStatus.setFormStatus('error');
            this.formStatus.setErrorMessage(
              typeof response.d === 'string' ? response.d : '',
            );
            callbacks.activateTable?.();
            if (response.m) {
              this.formStatus.setErrorDetail(response.m);
            }
            return of(response);
          }
          this.formStatus.setFormStatus('processing');
          this.formStatus.setLoadingBar('Iniciando importación', 20);
          return this.validation.validateExcelFile(config, callbacks).pipe(
            tap((validation) => {
              if (validation.d !== true) {
                this.shared.setCourseFlag(false);
              }
            }),
            catchError((error: unknown) => {
              this.shared.setCourseFlag(false);
              return throwError(() => error);
            }),
          );
        }),
      );
    });
  }
}

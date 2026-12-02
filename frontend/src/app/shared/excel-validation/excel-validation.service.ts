import { Injectable } from '@angular/core';
import { defer, Observable, tap, catchError, throwError } from 'rxjs';
import { FormStatusService } from '../form-status/form-status.service';
import { SharedService } from '../shared.service';
import { ValidateExcelRequest, ValidateExcelResponse } from '../shared.models';

export interface ExcelValidationCallbacks {
  onSuccess?: () => void;
  activateTable?: () => void;
  resetBonosTransporte?: () => void;
}

/**
 * Coordina la validación del archivo con el estado de la pantalla.
 * Debe proveerse junto a FormStatusService en la pantalla.
 */
@Injectable()
export class ExcelValidationService {
  constructor(
    private readonly shared: SharedService,
    private readonly formStatus: FormStatusService,
  ) {}

  validateExcelFile(
    config: ValidateExcelRequest,
    callbacks: ExcelValidationCallbacks = {},
  ): Observable<ValidateExcelResponse> {
    return defer(() => {
      this.formStatus.setLoadingBar('Validando formato de Excel', 25);
      if (config.FileType === 'BonosTransporte') {
        if (!callbacks.resetBonosTransporte) {
          throw new Error('Bonos Transporte requiere la limpieza de los indicadores de lote.');
        }
        callbacks.resetBonosTransporte();
      }
      const request: ValidateExcelRequest = {
        FileType: config.FileType,
        Extension: config.Extension,
        columns: config.columns,
        nulleable_columns: config.nulleable_columns,
        types: config.types,
        LogPage: config.LogPage,
        LogType: config.LogType,
        LogBody: config.LogBody,
      };
      return this.shared.validateExcel(request).pipe(
        catchError((error: unknown) => {
          this.formStatus.setFormStatus('error');
          this.formStatus.setErrorMessage('Error de comunicación (validate).');
          return throwError(() => error);
        }),
        tap((response) => {
          if (response.d === true) {
            this.formStatus.setLoadingBar('Iniciando importación', 50);
            callbacks.onSuccess?.();
          } else {
            this.formStatus.setFormStatus('error');
            this.formStatus.setErrorMessage(
              typeof response.d === 'string' ? response.d : 'La validación del archivo falló.',
            );
            callbacks.activateTable?.();
          }
        }),
      );
    });
  }
}

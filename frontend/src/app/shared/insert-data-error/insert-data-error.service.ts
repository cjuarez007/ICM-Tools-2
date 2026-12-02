import { Injectable } from '@angular/core';
import { FormStatusService } from '../form-status/form-status.service';
import { SharedService } from '../shared.service';

/**
 * Actualiza el estado de la pantalla cuando falla la solicitud de importacion.
 */
@Injectable()
export class InsertDataErrorService {
  constructor(
    private readonly shared: SharedService,
    private readonly formStatus: FormStatusService,
  ) {}

  insertDataOnError(_error: unknown): void {
    this.idOnError();
  }

  idOnError(): void {
    this.shared.setCourseFlag(false);
    this.formStatus.setFormStatus('error');
    this.formStatus.setErrorMessage('Error de comunicación (insert).');
    this.formStatus.setErrorDetail('');
  }
}

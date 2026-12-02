import { Injectable } from '@angular/core';
import { catchError, defer, mergeMap, Observable, of, throwError } from 'rxjs';
import { FormStatusService } from '../form-status/form-status.service';
import { SharedService } from '../shared.service';
import { FileCheckRequest } from '../shared.models';

/**
 * Elimina un archivo y muestra los errores en el formulario de la pantalla.
 * Debe proveerse junto a FormStatusService en cada pantalla.
 */
@Injectable()
export class FileDeleteService {
  constructor(
    private readonly shared: SharedService,
    private readonly formStatus: FormStatusService,
  ) {}

  deleteFile(path: string): Observable<void> {
    return this.handleDeletion(defer(() => this.shared.deleteFile(path)));
  }

  deleteUploadedFile(request: FileCheckRequest): Observable<void> {
    return this.handleDeletion(defer(() => this.shared.deleteUploadedFile(request)));
  }

  private handleDeletion(request: Observable<{ d: boolean }>): Observable<void> {
    return request.pipe(
      mergeMap((response) => response.d === true
        ? of(undefined)
        : throwError(() => new Error('El servidor no pudo eliminar el archivo.'))),
      catchError((error: unknown) => {
        this.formStatus.setFormStatus('error');
        this.formStatus.setErrorMessage(
          'Error al eliminar el Excel del servidor, favor de comunicarse con soporte.',
        );
        this.formStatus.setErrorDetail('');
        return throwError(() => error);
      }),
    );
  }
}

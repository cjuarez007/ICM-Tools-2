import { Injectable, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import type { Observable } from 'rxjs';
import { FileDownloadService } from '../file-download/file-download.service';
import { FormStatusService } from '../form-status/form-status.service';
import { InsertDataErrorService } from '../insert-data-error/insert-data-error.service';
import { ImportResponse } from '../shared.models';
import { SharedService } from '../shared.service';

export interface InsertDataSuccessOptions {
  logPage: string;
  uploadData: () => Observable<ImportResponse>;
  activateSuccess?: () => void | Promise<unknown>;
  activateTable?: () => void | Promise<unknown>;
}

@Injectable()
export class InsertDataSuccessService {
  private readonly currentMessage = signal('');
  readonly message = this.currentMessage.asReadonly();

  constructor(
    private readonly shared: SharedService,
    private readonly formStatus: FormStatusService,
    private readonly download: FileDownloadService,
    private readonly insertError: InsertDataErrorService,
  ) {}

  insertDataOnSuccess(response: ImportResponse, options: InsertDataSuccessOptions): Promise<void> {
    return this.idOnSuccess(response, options);
  }

  async idOnSuccess(response: ImportResponse, options: InsertDataSuccessOptions): Promise<void> {
    this.shared.setCourseFlag(false);
    this.currentMessage.set(response.r ?? '');

    switch (response.d) {
      case 6:
      case 1:
        this.formStatus.setLoadingBar('¡Completado!', 100);
        this.formStatus.setFormStatus('success');
        await options.activateSuccess?.();
        if (response.d === 6) {
          await this.downloadRequired(response.f);
        }
        break;
      case 2:
        this.formStatus.setLoadingBar('¡Carga parcial completada!', 100);
        this.formStatus.setFormStatus('partial');
        await options.activateSuccess?.();
        if (response.f) {
          await this.download.downloadAndDeleteFile(response.f);
        }
        break;
      case 3:
      case 4:
        this.formStatus.setLoadingBar(response.d === 3 ? '¡Completado con Errores!' : 'No se cargaron datos.', 100);
        this.setErrorMessage(response.r);
        await options.activateTable?.();
        if (response.d === 4) {
          await this.downloadRequired(response.f);
        } else if (response.f) {
          await this.download.downloadAndDeleteFile(response.f);
        }
        break;
      case 5:
        this.formStatus.setLoadingBar('¡Proceso Incompleto!', 90);
        this.setErrorMessage(response.r);
        await options.activateSuccess?.();
        await this.downloadRequired(response.f);
        if (await this.confirmPartial(options.logPage)) {
          this.formStatus.setFormStatus('processing');
          this.formStatus.setLoadingBar('Realizando carga parcial...', 90);
          let partial: ImportResponse;
          try {
            partial = await firstValueFrom(options.uploadData());
          } catch (error: unknown) {
            this.insertError.idOnError();
            throw error;
          }
          await this.idOnSuccess(partial, options);
        }
        break;
      default:
        this.setErrorMessage(response.r);
        await options.activateTable?.();
        this.formStatus.enableRetry();
        if (response.f) {
          await this.download.downloadAndDeleteFile(response.f);
        }
    }
  }

  private setErrorMessage(message: string | undefined): void {
    this.formStatus.setFormStatus('error');
    this.formStatus.setErrorMessage(message ?? '');
    this.formStatus.setErrorDetail('');
  }

  private async downloadRequired(path: string | null | undefined): Promise<void> {
    if (!path?.trim()) {
      throw new Error('La respuesta no incluye la ruta del reporte requerido.');
    }
    await this.download.downloadAndDeleteFile(path);
  }

  private async confirmPartial(logPage: string): Promise<boolean> {
    const { default: Swal } = await import('sweetalert2');
    const content = document.createElement('div');
    const title = document.createElement('strong');
    title.textContent = logPage;
    content.append('No fue posible concluir la carga de ', title, '.');
    const question = document.createElement('p');
    question.textContent = '¿Deseas cargar únicamente la información válida o corregir el archivo para una nueva importación?';
    content.appendChild(question);
    const reminder = document.createElement('small');
    reminder.textContent = 'Recuerda que cada importación reemplaza la información existente; asegúrate de incluir todos los registros.';
    content.appendChild(reminder);
    const result = await Swal.fire({
      icon: 'warning',
      iconColor: '#FFA500',
      title: 'Registros inválidos encontrados',
      html: content,
      showCancelButton: true,
      confirmButtonText: 'Continuar con la carga',
      cancelButtonText: 'Corregir archivo y reintentar',
      confirmButtonColor: '#28a745',
      cancelButtonColor: '#dc3545',
      reverseButtons: true,
      width: '600px',
      background: '#fefefe',
    });
    return result.isConfirmed;
  }
}

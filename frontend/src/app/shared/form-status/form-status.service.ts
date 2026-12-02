import { Injectable, signal } from '@angular/core';
import { FormStatus } from '../shared.models';

export interface FormStatusTarget {
  setFormStatus(status: FormStatus): void;
  enableRetry?(): void;
}

export interface LoadingBarTarget extends FormStatusTarget {
  setLoadingBar(status: string, value: number): void;
}

/**
 * Coordina el estado de un formulario y su barra de progreso.
 * Debe proveerse en cada pantalla para aislar sus estados.
 */
@Injectable()
export class FormStatusService {
  private readonly currentStatus = signal<FormStatus | null>(null);
  readonly status = this.currentStatus.asReadonly();
  private readonly currentError = signal('');
  readonly errorMessage = this.currentError.asReadonly();
  private readonly currentDetail = signal('');
  readonly errorDetail = this.currentDetail.asReadonly();
  private form?: FormStatusTarget;
  private progress?: LoadingBarTarget;

  setFormTarget(form: FormStatusTarget | undefined): void {
    this.form = form;
  }

  setProgressTarget(progress: LoadingBarTarget | undefined): void {
    this.progress = progress;
  }

  setFormStatus(status: FormStatus): void {
    if (!this.form || !this.progress) {
      throw new Error('El formulario de importación no está disponible.');
    }
    this.form.setFormStatus(status);
    this.progress.setFormStatus(status);
    this.currentStatus.set(status);
    if (status !== 'error') {
      this.currentError.set('');
      this.currentDetail.set('');
    }
  }

  setErrorMessage(message: string): void {
    this.currentError.set(message);
  }

  setErrorDetail(message: string): void {
    this.currentDetail.set(message);
  }

  enableRetry(): void {
    if (!this.form?.enableRetry) {
      throw new Error('El formulario no permite habilitar el reintento.');
    }
    this.form.enableRetry();
  }

  setLoadingBar(status: string, value: number): void {
    if (!this.progress) {
      throw new Error('La barra de progreso no está disponible.');
    }
    this.progress.setLoadingBar(status, value);
  }
}

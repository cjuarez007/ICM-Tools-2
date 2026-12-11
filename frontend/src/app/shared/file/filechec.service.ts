import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, catchError, tap, throwError } from 'rxjs';

import {  UploadResponse } from './upload-response';


@Injectable()
export class FileChecService {

  private readonly baseUrl = '/api/file';

  constructor(
    private readonly http: HttpClient,
  ) {}

  checkFileExists(screen: string): Observable<UploadResponse> {
    return this.http.post<UploadResponse>(
      `${this.baseUrl}/${screen}/checkexists`,
      {}
    );
  }

  validateFile(operation: string): Observable<UploadResponse> {
    return this.http.post<UploadResponse>(
      `${this.baseUrl}/${operation}/validate`,
      {}
    );
  }
}


/*
).pipe(
      tap(response => {
        if (response.d !== true) {
          this.shared.setCourseFlag(false);
          this.formStatus.setFormStatus('error');
          this.formStatus.setErrorMessage(
            typeof response.d === 'string'
              ? response.d
              : 'No se pudo verificar el archivo.'
          );
          this.formStatus.setErrorDetail(response.m ?? '');
        }
      }),
      catchError((error: unknown) => {
        this.shared.setCourseFlag(false);
        this.formStatus.setFormStatus('error');
        this.formStatus.setErrorMessage('Error de comunicación (checkexists).');
        this.formStatus.setErrorDetail(
          'No se pudo comprobar la existencia del archivo.'
        );

        return throwError(() => error);
      })*/
import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import type { FileCheckRequest, FileCheckResponse, ImportResponse, ValidateExcelResponse } from '../../../shared/shared.models';

interface EnfoqueImportRequest extends FileCheckRequest {
  Society: string;
  PersonnelDivision: string;
}

@Injectable()
export class EnfoqueService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/enfoque';

  uploadFile(file: File): Observable<FileCheckResponse> {
    const form = new FormData();
    form.append('file', file);
    return this.http.post<FileCheckResponse>(`${this.baseUrl}/uploadfile`, form);
  }

  importar(request: EnfoqueImportRequest): Observable<ImportResponse> {
    return this.http.post<ImportResponse>(`${this.baseUrl}/insertar`, request);
  }

  validar(request: FileCheckRequest) {
    return this.http.post<ValidateExcelResponse>(`${this.baseUrl}/validate`, request);
  }
}

import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import type { FileCheckRequest, ImportResponse } from '../../../shared/shared.models';

interface EnfoqueImportRequest extends FileCheckRequest {
  Society: string;
  PersonnelDivision: string;
}

@Injectable()
export class EnfoqueService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/enfoque';

  getCsrfToken(): Observable<{ token: string }> {
    return this.http.get<{ token: string }>(`${this.baseUrl}/csrf`);
  }

  importar(request: EnfoqueImportRequest, token: string): Observable<ImportResponse> {
    return this.http.post<ImportResponse>(`${this.baseUrl}/insertar`, request, {
      headers: { 'X-XSRF-Token': token },
    });
  }
}

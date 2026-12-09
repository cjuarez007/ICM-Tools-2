import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import type { FileCheckRequest, FileCheckResponse, ImportResponse } from '../../../shared/shared.models';

interface ExcepcionesImportRequest extends FileCheckRequest {
  Society: string;
  PersonnelDivision: string;
  Period: string;
}

export type ExcepcionesConfigResponse = { d: true; r: string } | { d: false };

@Injectable()
export class ExcepcionesConfigurationService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/excepciones';

  listarConfiguracion(request: { Society: string; PersonnelDivision: string }): Observable<ExcepcionesConfigResponse> {
    return this.http.post<ExcepcionesConfigResponse>(`${this.baseUrl}/configuracion/exceptionconfig`, request);
  }
}

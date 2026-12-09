import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import type { FileCheckRequest, FileCheckResponse, ImportResponse } from '../../../shared/shared.models';

interface ExcepcionesImportRequest extends FileCheckRequest {
  Society: string;
  PersonnelDivision: string;
  Period: string;
}

export interface ExcepcionesHistorialRequest {
  Society: string;
  PersonnelDivision: string;
  Period: string;
}

export interface ExcepcionesDetalleHistorialRequest {
  LotData: string;
}

/** `d` es la tabla HTML del historial, o `false` si no hay cargas. */
export interface HistorialCargasResponse {
  d: string | false;
}

@Injectable()
export class ExcepcionesConfigurationService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/excepciones';

  historialCargas(request: ExcepcionesHistorialRequest): Observable<HistorialCargasResponse> {
    return this.http.post<HistorialCargasResponse>(`${this.baseUrl}/selectexceptionshistory`, request);
  }

  detalleHistorial(request: ExcepcionesDetalleHistorialRequest): Observable<HistorialCargasResponse> {
    return this.http.post<HistorialCargasResponse>(`${this.baseUrl}/selectexceptionshistorydetails`, request);
  }
}

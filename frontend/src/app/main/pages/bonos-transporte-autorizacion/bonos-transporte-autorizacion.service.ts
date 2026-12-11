import { HttpClient, HttpResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ConfigService } from '../../../shared/config/config.service';

export interface BonosTransporteAutorizacionAccessResponse {
  tienePermiso: boolean;
}

@Injectable()
export class BonosTransporteAutorizacionService {
  private readonly http = inject(HttpClient);
  private readonly config = inject(ConfigService);
  private readonly pageUrl = '/api/bonotransporteautorizacion';

  private get baseUrl(): string {
    return `${this.config.apiUrl.replace(/\/+$/, '')}${this.pageUrl}`;
  }

  checkAccess(): Observable<BonosTransporteAutorizacionAccessResponse> {
    return this.http.get<BonosTransporteAutorizacionAccessResponse>(
      `${this.baseUrl}/access`,
    );
  }

  autorizarPeriodo(periodo: string, comentarios: string): Observable<unknown> {
    return this.http.put<unknown>(`${this.baseUrl}/autorizarperiodo`, {
      Periodo: periodo, Comentarios: comentarios,
    });
  }

  rechazarRegistro(detalle: string, comentarios: string): Observable<unknown> {
    return this.http.put<unknown>(`${this.baseUrl}/rechazarregistro`, {
      Detalle: detalle, Comentarios: comentarios,
    });
  }

  rechazarLote(lote: number, periodo: string, comentarios: string): Observable<unknown> {
    return this.http.put<unknown>(`${this.baseUrl}/rechazarlote`, {
      LoteId: lote, Periodo: periodo, Comentarios: comentarios,
    });
  }

  consultar(action: string, parameters: Record<string, string>): Observable<HttpResponse<unknown>> {
    return this.http.get<unknown>(`${this.baseUrl}/${action}`, {
      params: parameters,
      headers: { Accept: 'application/json' },
      credentials: 'same-origin',
      cache: 'no-store',
      observe: 'response',
    });
  }
}

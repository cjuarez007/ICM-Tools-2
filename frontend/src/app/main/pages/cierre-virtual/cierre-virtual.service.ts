import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export interface PeriodoCierreVirtual {
  periodId: string;
  periodName: string;
}

@Injectable()
export class CierreVirtualService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/cierrevirtual';

  /** Periodos del modelo del usuario de sesion; null cuando no hay periodos (204). */
  cargarPeriodos(): Observable<PeriodoCierreVirtual[] | null> {
    return this.http.get<PeriodoCierreVirtual[] | null>(`${this.baseUrl}/periods`);
  }
}

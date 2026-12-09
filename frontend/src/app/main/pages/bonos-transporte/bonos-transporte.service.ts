import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ConfigService } from '../../../shared/config/config.service';
import { FileCheckRequest } from '../../../shared/shared.models';

export interface BonosTransporteInsertDataRequest extends FileCheckRequest {
  Period: string;
  Society: string;
  PersonnelDivision: string;
}

export interface BonosTransporteSociedad {
  IDSociety: string;
  Description: string;
}

export interface BonosTransporteDivision {
  personalDivision: string;
  description: string;
}

export interface BonosTransporteAccessResponse {
  model: string;
}

export interface BonosTransporteUploadResponse {
  d: boolean;
  r: string;
}

export interface BonosTransporteInsertDataResponse {
  d: { Success: boolean } | string;
  lote?: number;
  f?: string | null;
}

export interface BonosTransporteValidateInfoResponse {
  d: {
    Success: boolean;
    HasConflicts?: boolean;
    Html?: string;
    DownloadId?: string;
  };
}

@Injectable()
export class BonosTransporteService {
  private readonly http = inject(HttpClient);
  private readonly config = inject(ConfigService);
  private readonly pageUrl = '/api/bonostransporte';

  private get baseUrl(): string {
    return `${this.config.apiUrl.replace(/\/+$/, '')}${this.pageUrl}`;
  }

  checkAccess(): Observable<BonosTransporteAccessResponse> {
    return this.http.get<BonosTransporteAccessResponse>(`${this.baseUrl}/access`);
  }

  getSocieties(): Observable<BonosTransporteSociedad[]> {
    return this.http.get<BonosTransporteSociedad[]>(`${this.baseUrl}/societies`);
  }

  getPersonnelDivisions(society: string): Observable<BonosTransporteDivision[]> {
    return this.http.get<BonosTransporteDivision[]>(`${this.baseUrl}/personneldivisions`, {
      params: { Society: society },
    });
  }

  uploadFile(file: File): Observable<BonosTransporteUploadResponse> {
    const body = new FormData();
    body.append('file', file);
    return this.http.post<BonosTransporteUploadResponse>(`${this.baseUrl}/uploadfile`, body);
  }

  insertData(request: BonosTransporteInsertDataRequest): Observable<BonosTransporteInsertDataResponse> {
    return this.http.post<BonosTransporteInsertDataResponse>(`${this.baseUrl}/insertData`, request);
  }

  validateInfo(): Observable<BonosTransporteValidateInfoResponse> {
    return this.http.post<BonosTransporteValidateInfoResponse>(`${this.baseUrl}/ValidateInfo`, null);
  }
}

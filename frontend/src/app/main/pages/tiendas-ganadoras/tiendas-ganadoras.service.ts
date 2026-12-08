import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ConfigService } from '../../../shared/config/config.service';
import { FileCheckRequest, ImportResponse } from '../../../shared/shared.models';

interface AccessResponse {
  loginPage: string;
}

interface UploadResponse {
  d: boolean;
  r: string;
}

@Injectable()
export class TiendasGanadorasService {
  private readonly http = inject(HttpClient);
  private readonly config = inject(ConfigService);
  private readonly pageUrl = '/api/tiendasganadoras';

  private get baseUrl(): string {
    return `${this.config.apiUrl.replace(/\/+$/, '')}${this.pageUrl}`;
  }

  checkAccess(): Observable<AccessResponse> {
    return this.http.post<AccessResponse>(`${this.baseUrl}/access`, {});
  }

  uploadFile(file: File): Observable<UploadResponse> {
    const body = new FormData();
    body.append('file', file);
    return this.http.post<UploadResponse>(`${this.baseUrl}/uploadfile`, body);
  }

  insertData(request: FileCheckRequest): Observable<ImportResponse> {
    return this.http.post<ImportResponse>(`${this.baseUrl}/insertdata`, request);
  }

  uploadData(): Observable<ImportResponse> {
    return this.http.post<ImportResponse>(`${this.baseUrl}/uploaddata`, {});
  }
}
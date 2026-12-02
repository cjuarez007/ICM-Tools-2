import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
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
  private readonly baseUrl = '/api/tiendasganadoras';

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
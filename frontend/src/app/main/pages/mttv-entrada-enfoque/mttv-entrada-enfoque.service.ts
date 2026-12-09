import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { SharedService } from '../../../shared/shared.service';
import type { FileCheckRequest, FileCheckResponse, ImportResponse, ValidateExcelResponse } from '../../../shared/shared.models';

@Injectable()
export class MttvEntradaEnfoqueService {
  private readonly http = inject(HttpClient);
  private readonly shared = inject(SharedService);
  private readonly baseUrl = '/api/mttventradaenfoque';

  uploadFile(file: File) {
    const form = new FormData();
    form.append('file', file);
    return this.shared.withLocalSession(this.http.post<FileCheckResponse>(`${this.baseUrl}/uploadfile`, form));
  }

  importar({ FileType, Extension }: FileCheckRequest) {
    return this.http.post<ImportResponse>(`${this.baseUrl}/insertdata`, { FileType, Extension });
  }

  validar(request: FileCheckRequest) {
    return this.http.post<ValidateExcelResponse>(`${this.baseUrl}/validate`, request);
  }
}

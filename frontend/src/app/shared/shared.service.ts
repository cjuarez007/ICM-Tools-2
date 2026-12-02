import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { map, Observable } from 'rxjs';
import {
  CatalogOption,
  FileCheckRequest,
  FileCheckResponse,
  ImportResponse,
  PageConfig,
  PersonnelDivisionResponse,
  ValidateExcelRequest,
  ValidateExcelResponse,
} from './shared.models';

@Injectable({ providedIn: 'root' })
export class SharedService {
  private courseFlag = false;

  constructor(private readonly http: HttpClient) {}

  isImportInProgress(): boolean {
    return this.courseFlag;
  }

  getSuccessMessage(page: string, cantidadTotal = 0): Observable<ImportResponse> {
    const params = new HttpParams()
      .set('pantalla', page)
      .set('cantidadTotal', String(cantidadTotal));
    return this.http.get<ImportResponse>('/api/shared/successmessage', { params });
  }

  loadSocieties(): Observable<CatalogOption[]> {
    return this.http.get<{ IDSociety: string; Description: string }[]>('/api/shared/societies').pipe(
      map((societies) => societies.map((society) => ({
        value: society.IDSociety,
        text: society.Description,
        label: society.Description,
      }))),
    );
  }

  loadPersonnelDivisions(society: string): Observable<PersonnelDivisionResponse> {
    const params = new HttpParams().set('Society', society);
    return this.http.get<PersonnelDivisionResponse>('/api/shared/personneldivisions', { params });
  }

  loadPersonnelDivisionsEx(society: string): Observable<PersonnelDivisionResponse> {
    const params = new HttpParams().set('Society', society);
    return this.http.get<PersonnelDivisionResponse>('/api/shared/personneldivisionsex', { params });
  }

  loadAllPersonnelDivisionsEx(society: string): Observable<PersonnelDivisionResponse> {
    const params = new HttpParams().set('Society', society);
    return this.http.get<PersonnelDivisionResponse>('/api/shared/allpersonneldivisionsex', { params });
  }

  checkFileExists(request: FileCheckRequest): Observable<FileCheckResponse> {
    return this.http.post<FileCheckResponse>('/api/files/checkexists', request);
  }

  validateExcel(request: ValidateExcelRequest): Observable<ValidateExcelResponse> {
    return this.http.post<ValidateExcelResponse>('/api/files/validate', request);
  }

  insertData(apiUrl: string): Observable<ImportResponse> {
    return this.http.post<ImportResponse>(apiUrl, {});
  }

  deleteFile(filePath: string): Observable<{ d: boolean }> {
    return this.http.delete<{ d: boolean }>('/api/files/delete', {
      body: { FilePath: filePath },
    });
  }

  deleteUploadedFile(request: FileCheckRequest): Observable<{ d: boolean }> {
    return this.http.delete<{ d: boolean }>('/api/files/deleteuploaded', { body: request });
  }

  deleteAll(fileType: string): Observable<void> {
    return this.http.delete<void>('/api/files/deleteall', {
      body: { FilePath: fileType },
    });
  }

  beforeUploadStarts(file: File, pageConfig: PageConfig): void {
    const name = file.name.trim();
    const dotIndex = name.lastIndexOf('.');
    const extension = dotIndex >= 0 ? name.substring(dotIndex + 1).toLowerCase() : '';

    if (extension !== 'xlsx' && extension !== 'csv') {
      throw new Error('Tipo de archivo inválido (Solo .xlsx y .csv).');
    }

    if (file.size > pageConfig.maxFileSize) {
      const maximumMb = (pageConfig.maxFileSize / 1048576).toFixed(2);
      throw new Error(`Archivo muy pesado (máximo ${maximumMb} Mb).`);
    }

    pageConfig.Extension = dotIndex >= 0 ? name.substring(dotIndex) : '';
  }

  validateFileInitialName(file: File): boolean {
    return file.name.trim().toLowerCase().startsWith('inicial_');
  }

  validateFileFinalName(file: File): boolean {
    return file.name.trim().toLowerCase().startsWith('final_');
  }

  async uploadError(): Promise<void> {
    this.courseFlag = false;
  }

  async uploadComplete(): Promise<void> {
    // El componente Angular debe actualizar el estado mediante setFormStatus.
  }

  setCourseFlag(value: boolean): void {
    this.courseFlag = value;
  }
}

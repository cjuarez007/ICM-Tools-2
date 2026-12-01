import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable, firstValueFrom, map } from 'rxjs';
import {
  CatalogOption,
  ExcepcionesImportRequest,
  FileCheckRequest,
  ImportResponse,
  PageConfig,
  PersonnelDivisionResponse,
  ValidateExcelRequest,
  FileValidationResponse,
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
    // return this.http.get<CatalogOption[]>('/api/shared/societies');
    return this.http
      .get<{ IDSociety: string; Description: string }[]>('/api/shared/societies')
      .pipe(
        map((items) =>
          (items ?? []).map((item) => ({
            value: item.IDSociety,
            text: item.Description,
          })),
        ),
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

  checkFileExists(request: FileCheckRequest): Observable<FileValidationResponse> {
    return this.http.post<FileValidationResponse>('/api/files/checkexists', request);
  }

  uploadFile(file: File, fileType: string): Observable<{ d: boolean; m?: string }> {
    const form = new FormData();
    form.append('file', file);
    form.append('fileType', fileType);
    return this.http.post<{ d: boolean; m?: string }>('/api/files/upload', form);
  }

  validateExcel(request: ValidateExcelRequest): Observable<FileValidationResponse> {
    return this.http.post<FileValidationResponse>('/api/files/validate', request);
  }

  insertData(apiUrl: string): Observable<ImportResponse> {
    return this.http.post<ImportResponse>(apiUrl, {});
  }

  getExcepcionesCsrfToken(): Observable<{ token: string }> {
    return this.http.get<{ token: string }>('/api/excepciones/csrf');
  }

  importarExcepciones(request: ExcepcionesImportRequest, token: string): Observable<ImportResponse> {
    return this.http.post<ImportResponse>('/api/excepciones/insertar', request, {
      headers: { 'X-XSRF-Token': token },
    });
  }

  deleteFile(filePath: string): Observable<void> {
    return this.http.delete<void>('/api/files/delete', {
      body: { FilePath: filePath },
    });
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

  async downloadAndDeleteFile(serverFilePath: string): Promise<void> {
    if (!serverFilePath) {
      throw new Error('Se requiere una ruta de archivo válida para descargar y eliminar');
    }

    const filename = serverFilePath.split('\\').pop()?.split('/').pop();
    if (!filename) {
      throw new Error('No se pudo determinar el nombre del archivo');
    }

    const response = await firstValueFrom(
      this.http.get(`/api/files/download?filename=${encodeURIComponent(filename)}`, {
        responseType: 'blob',
      }),
    );

    const url = URL.createObjectURL(response);
    const anchor = document.createElement('a');
    anchor.href = url;
    anchor.download = filename;
    document.body.appendChild(anchor);
    anchor.click();
    anchor.remove();
    URL.revokeObjectURL(url);

    await firstValueFrom(this.deleteFile(serverFilePath));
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

import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { BehaviorSubject, Observable, map } from 'rxjs';
import {
  CatalogOption,
  FileCheckRequest,
  FileValidationResponse,
  ImportResponse,
  ImportResult,
  PageConfig,
  PeriodResponse,
  PersonnelDivisionResponse,
  SharedPersonnelDivision,
  ValidateExcelRequest,
  FormStatus,
  ImportFormState,
} from './shared.models';

@Injectable({ providedIn: 'root' })
export class SharedService {
  private courseFlag = false;
  private readonly formStateSubject = new BehaviorSubject<ImportFormState>({
    status: 'newfile',
    progress: 0,
  });

  readonly formState$ = this.formStateSubject.asObservable();

  constructor(private readonly http: HttpClient) {}

  isImportInProgress(): boolean {
    return this.courseFlag;
  }

  getSuccessMessage(page: string, cantidadTotal = 0): Observable<ImportResponse> {
    const params = new HttpParams()
      .set('pantalla', page)
      .set('cantidadTotal', String(cantidadTotal));
    return this.http.get<ImportResponse>('/shared/successmessage', { params });
  }

  loadSocieties(): Observable<CatalogOption[]> {
    return this.http.get<Array<{ Value: string | number; Text: string } | { IDSociety: string | number; Description: string }>>(
      '/shared/societies',
    ).pipe(
      map((societies) => societies.map((society) => {
        const value = 'Value' in society ? society.Value : society.IDSociety;
        const text = 'Text' in society ? society.Text : society.Description;
        return { value, text, label: text };
      })),
    );
  }

  loadPersonnelDivisions(society: string): Observable<SharedPersonnelDivision[]> {
    const params = new HttpParams().set('society', society);
    return this.http.get<SharedPersonnelDivision[]>('/shared/personneldivisions', { params });
  }

  loadPersonnelDivisionsEx(society: string): Observable<PersonnelDivisionResponse> {
    const params = new HttpParams().set('society', society);
    return this.http.get<PersonnelDivisionResponse>(
      '/shared/personneldivisionsex', { params },
    );
  }

  loadPeriods(model: string, limit?: number): Observable<PeriodResponse[]> {
    let params = new HttpParams().set('model', model);
    if (limit !== undefined) params = params.set('limit', limit);
    return this.http.get<PeriodResponse[]>('/shared/periods', { params });
  }

  loadAllPersonnelDivisionsEx(society: string): Observable<PersonnelDivisionResponse> {
    const params = new HttpParams().set('Society', society);
    return this.http.get<PersonnelDivisionResponse>('/api/shared/allpersonneldivisionsex', { params });
  }

  checkFileExists(request: FileCheckRequest): Observable<FileValidationResponse> {
    this.courseFlag = true;
    return this.http.post<FileValidationResponse>('/api/files/checkexists', request);
  }

  uploadFile(file: File, fileType: string): Observable<{ d: boolean; m?: string }> {
    const form = new FormData();
    form.append('file', file);
    form.append('fileType', fileType);
    return this.http.post<{ d: boolean; m?: string }>('/api/files/upload', form);
  }

  validateExcel(request: ValidateExcelRequest): Observable<FileValidationResponse> {
    this.courseFlag = true;
    return this.http.post<FileValidationResponse>('/api/files/validate', request);
  }

  insertData(apiUrl: string): Observable<ImportResponse> {
    this.courseFlag = true;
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

  beforeUploadStarts(file: File, pageConfig: PageConfig, secondFile?: File): void {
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

    if (secondFile) {
      const secondName = secondFile.name.trim();
      const secondDotIndex = secondName.lastIndexOf('.');
      const secondExtension = secondDotIndex >= 0 ? secondName.substring(secondDotIndex + 1).toLowerCase() : '';

      if (secondExtension !== 'xlsx' && secondExtension !== 'csv') {
        throw new Error('Tipo de archivo inválido para el segundo archivo (Solo .xlsx y .csv).');
      }

      if (secondFile.size > pageConfig.maxFileSize) {
        const maximumMb = (pageConfig.maxFileSize / 1048576).toFixed(2);
        throw new Error(`Archivo muy pesado para el segundo archivo (máximo ${maximumMb} Mb).`);
      }

      pageConfig.SecondaryExtension = secondDotIndex >= 0 ? secondName.substring(secondDotIndex) : '';

      if (pageConfig.SecondaryExtension !== pageConfig.Extension) {
        throw new Error('La extensión de los archivos cargados no coinciden.');
      }
    }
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

  setFormStatus(status: FormStatus, options?: {
    progress?: number;
    message?: string;
    downloadFile?: string;
    selectors?: number;
  }): void {
    const current = this.formStateSubject.value;

    this.formStateSubject.next({
      status,
      progress: options?.progress ?? (
        status === 'processing' ? current.progress :
        status === 'success' || status === 'partial' ? 100 :
        status === 'error' ? current.progress : 0
      ),
      message: options?.message,
      downloadFile: options?.downloadFile,
      selectors: options?.selectors ?? 0,
    });

    if (status === 'error' || status === 'fail' || status === 'success' || status === 'partial') {
      this.courseFlag = false;
    }
  }

  setLoadingBar(status: string, loadingValue: number): void {
    const current = this.formStateSubject.value;
    this.formStateSubject.next({
      ...current,
      progress: loadingValue,
      message: `${status} ${loadingValue}%`,
    });
  }

  classifyImportResponse(response: ImportResponse): ImportResult {
    const code = typeof response.d === 'number' ? response.d : 0;

    if (code !== 1 && code !== 2 && code !== 3 && code !== 4 && code !== 5 && code !== 6) {
      return {
        code: code as ImportResult['code'],
        requiresDownload: Boolean(response.f),
        isSuccess: false,
        isPartial: false,
        requiresReview: false,
        message: response.r,
        file: response.f ?? undefined,
      };
    }

    return {
      code,
      requiresDownload: code === 2 || code === 3 || code === 4 || code === 5 || code === 6,
      isSuccess: code === 1 || code === 6,
      isPartial: code === 2,
      requiresReview: code === 5,
      message: response.r,
      file: response.f ?? undefined,
    };
  }

}

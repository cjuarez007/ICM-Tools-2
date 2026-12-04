import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Injectable, isDevMode } from '@angular/core';
import { BehaviorSubject, catchError, map, Observable, switchMap, throwError } from 'rxjs';
import {
  CatalogOption,
  FileCheckRequest,
  FileCheckResponse,
  ImportResponse,
  ImportResult,
  PageConfig,
  PersonnelDivisionResponse,
  ValidateExcelRequest,
  FormStatus,
  ImportFormState,
  PeriodResponse,
  ValidateExcelResponse,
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
    return this.http.get<ImportResponse>('/api/shared/successmessage', { params });
  }

  createTemporarySession(): Observable<void> {
    return this.http.post<void>('/api/login', {});
  }

  withLocalSession<T>(request: Observable<T>): Observable<T> {
    return request.pipe(
      catchError((error: unknown) => {
        if (isDevMode() && ['localhost', '127.0.0.1', '[::1]'].includes(location.hostname)
            && error instanceof HttpErrorResponse && error.status === 401) {
          return this.createTemporarySession().pipe(switchMap(() => request));
        }
        return throwError(() => error);
      }),
    );
  }

  loadSocieties(allowLocalLogin = false): Observable<(CatalogOption & { value: string; text: string; label: string })[]> {
    const request = this.http.get<{ IDSociety: string; Description: string }[]>('/api/shared/societies');
    return (allowLocalLogin ? this.withLocalSession(request) : request).pipe(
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

loadPeriods(model: string, limit?: number): Observable<PeriodResponse[]> {
  let params = new HttpParams().set('model', model);

  if (limit !== undefined) {
    params = params.set('limit', limit);
  }

  return this.http.get<PeriodResponse[]>('/api/shared/periods', { params });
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
        file: response.f,
      };
    }

    return {
      code,
      requiresDownload: code === 2 || code === 3 || code === 4 || code === 5 || code === 6,
      isSuccess: code === 1 || code === 6,
      isPartial: code === 2,
      requiresReview: code === 5,
      message: response.r,
      file: response.f,
    };
  }
}

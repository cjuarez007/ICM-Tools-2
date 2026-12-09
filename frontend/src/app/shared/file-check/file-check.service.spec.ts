import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ExcelValidationService } from '../excel-validation/excel-validation.service';
import { FileCheckService } from './file-check.service';
import { FormStatusService } from '../form-status/form-status.service';
import { FormStatus, ValidateExcelRequest } from '../shared.models';
import { SharedService } from '../shared.service';

describe('FileCheckService', () => {
  const config: ValidateExcelRequest = {
    FileType: 'TiendasGanadoras', Extension: '.csv', columns: ['Plaza'],
    nulleable_columns: [], types: ['string'], LogPage: 'Tiendas Ganadoras',
    LogType: 'Carga', LogBody: 'Validación',
  };
  let service: FileCheckService;
  let formStatus: FormStatusService;
  let shared: SharedService;
  let http: HttpTestingController;
  let form: { setFormStatus: ReturnType<typeof vi.fn<(status: FormStatus) => void>> };
  let progress: {
    setLoadingBar: ReturnType<typeof vi.fn<(status: string, value: number) => void>>;
    setFormStatus: ReturnType<typeof vi.fn<(status: FormStatus) => void>>;
  };

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(),
        FormStatusService, ExcelValidationService, FileCheckService],
    });
    service = TestBed.inject(FileCheckService);
    formStatus = TestBed.inject(FormStatusService);
    shared = TestBed.inject(SharedService);
    http = TestBed.inject(HttpTestingController);
    form = { setFormStatus: vi.fn<(status: FormStatus) => void>() };
    progress = {
      setLoadingBar: vi.fn<(status: string, value: number) => void>(),
      setFormStatus: vi.fn<(status: FormStatus) => void>(),
    };
    formStatus.setFormTarget(form);
    formStatus.setProgressTarget(progress);
  });

  afterEach(() => http.verify());

  it('checks, validates and calls back in order', () => {
    const success = vi.fn();
    const result = vi.fn();
    service.checkFileExists(config, { onSuccess: success }).subscribe(result);
    expect(shared.isImportInProgress()).toBe(true);
    expect(progress.setLoadingBar).toHaveBeenCalledWith('Verificando archivo...', 10);
    const check = http.expectOne('/api/files/checkexists');
    expect(check.request.body).toEqual({ FileType: 'TiendasGanadoras', Extension: '.csv' });
    http.expectNone('/api/files/validate');
    check.flush({ d: true });
    expect(formStatus.status()).toBe('processing');
    expect(progress.setLoadingBar).toHaveBeenCalledWith('Iniciando importación', 20);
    expect(progress.setLoadingBar).toHaveBeenCalledWith('Validando formato de Excel', 25);
    const validate = http.expectOne('/api/files/validate');
    expect(validate.request.body).toEqual(config);
    expect(success).not.toHaveBeenCalled();
    validate.flush({ d: true });
    expect(success).toHaveBeenCalledOnce();
    expect(result).toHaveBeenCalledWith({ d: true });
    expect(shared.isImportInProgress()).toBe(true);
  });

  it('shows missing-file detail and skips validation', () => {
    const success = vi.fn();
    const activateTable = vi.fn();
    service.checkFileExists(config, { onSuccess: success, activateTable }).subscribe();
    http.expectOne('/api/files/checkexists').flush({ d: false, m: 'Archivo inexistente' });
    expect(formStatus.status()).toBe('error');
    expect(formStatus.errorMessage()).toBe('');
    expect(formStatus.errorDetail()).toBe('Archivo inexistente');
    expect(activateTable).toHaveBeenCalledOnce();
    expect(shared.isImportInProgress()).toBe(false);
    expect(success).not.toHaveBeenCalled();
    http.expectNone('/api/files/validate');
  });

  it('updates the format errors before activating the table and applies the detail afterward', () => {
    formStatus.setErrorDetail('Detalle anterior');
    const activateTable = vi.fn(() => {
      expect(formStatus.status()).toBe('error');
      expect(formStatus.errorMessage()).toContain('Delimitador incorrecto');
      expect(formStatus.errorDetail()).toBe('Detalle anterior');
    });
    service.checkFileExists(config, { activateTable }).subscribe();
    http.expectOne('/api/files/checkexists').flush({
      d: '<table><tr><td>Delimitador incorrecto</td></tr></table>',
      m: 'Detalle nuevo',
    });
    expect(activateTable).toHaveBeenCalledOnce();
    expect(formStatus.errorDetail()).toBe('Detalle nuevo');
  });

  it('leaves the existing detail unchanged when the response has no message', () => {
    formStatus.setErrorDetail('Detalle anterior');
    service.checkFileExists(config).subscribe();
    http.expectOne('/api/files/checkexists').flush({ d: false });
    expect(formStatus.errorMessage()).toBe('');
    expect(formStatus.errorDetail()).toBe('Detalle anterior');
  });

  it('preserves HTML validation failures from the existence check', () => {
    service.checkFileExists(config).subscribe();
    http.expectOne('/api/files/checkexists').flush({ d: '<table><tr><td>Delimitador incorrecto</td></tr></table>' });
    expect(formStatus.errorMessage()).toContain('Delimitador incorrecto');
    expect(shared.isImportInProgress()).toBe(false);
    http.expectNone('/api/files/validate');
  });

  it('reports and propagates check communication errors without validating', () => {
    const error = vi.fn();
    service.checkFileExists(config).subscribe({ error });
    http.expectOne('/api/files/checkexists').flush({}, { status: 500, statusText: 'Error' });
    expect(formStatus.errorMessage()).toBe('Error de comunicación (checkexists).');
    expect(formStatus.errorDetail()).toContain('No se pudo cargar el documento');
    expect(shared.isImportInProgress()).toBe(false);
    expect(error).toHaveBeenCalledOnce();
    http.expectNone('/api/files/validate');
  });

  it('retains validation errors instead of replacing them with check errors', () => {
    const error = vi.fn();
    service.checkFileExists(config).subscribe({ error });
    http.expectOne('/api/files/checkexists').flush({ d: true });
    http.expectOne('/api/files/validate').flush({}, { status: 500, statusText: 'Error' });
    expect(formStatus.errorMessage()).toBe('Error de comunicación (validate).');
    expect(shared.isImportInProgress()).toBe(false);
    expect(error).toHaveBeenCalledOnce();
  });

  it('clears the in-progress flag after a rejected validation', () => {
    service.checkFileExists(config).subscribe();
    http.expectOne('/api/files/checkexists').flush({ d: true });
    http.expectOne('/api/files/validate').flush({ d: '<table><tr><td>Formato inválido</td></tr></table>' });
    expect(formStatus.errorMessage()).toContain('Formato inválido');
    expect(shared.isImportInProgress()).toBe(false);
  });
});

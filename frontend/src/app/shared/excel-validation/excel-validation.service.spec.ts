import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ExcelValidationService } from './excel-validation.service';
import { FormStatusService } from '../form-status/form-status.service';
import { FormStatus, ValidateExcelRequest } from '../shared.models';

describe('ExcelValidationService', () => {
  const request: ValidateExcelRequest = {
    FileType: 'TiendasGanadoras',
    Extension: '.xlsx',
    columns: ['Plaza', 'Tienda', 'IDConcurso'],
    nulleable_columns: [],
    types: ['string', 'string', 'string'],
    LogPage: 'Tiendas Ganadoras',
    LogType: 'Carga',
    LogBody: 'Validación',
  };
  let service: ExcelValidationService;
  let formStatus: FormStatusService;
  let http: HttpTestingController;
  let form: { setFormStatus: ReturnType<typeof vi.fn<(status: FormStatus) => void>> };
  let progress: {
    setFormStatus: ReturnType<typeof vi.fn<(status: FormStatus) => void>>;
    setLoadingBar: ReturnType<typeof vi.fn<(status: string, value: number) => void>>;
  };

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), FormStatusService, ExcelValidationService],
    });
    service = TestBed.inject(ExcelValidationService);
    formStatus = TestBed.inject(FormStatusService);
    http = TestBed.inject(HttpTestingController);
    form = { setFormStatus: vi.fn<(status: FormStatus) => void>() };
    progress = {
      setFormStatus: vi.fn<(status: FormStatus) => void>(),
      setLoadingBar: vi.fn<(status: string, value: number) => void>(),
    };
    formStatus.setFormTarget(form);
    formStatus.setProgressTarget(progress);
  });

  afterEach(() => http.verify());

  it('sends the configured fields and invokes success only after successful validation', () => {
    const success = vi.fn();
    service.validateExcelFile(request, { onSuccess: success }).subscribe();
    expect(progress.setLoadingBar).toHaveBeenCalledWith('Validando formato de Excel', 25);
    const call = http.expectOne('/api/files/validate');
    expect(call.request.method).toBe('POST');
    expect(call.request.body).toEqual(request);
    expect(success).not.toHaveBeenCalled();
    call.flush({ d: true });
    expect(progress.setLoadingBar).toHaveBeenLastCalledWith('Iniciando importación', 50);
    expect(success).toHaveBeenCalledOnce();
    expect(form.setFormStatus).not.toHaveBeenCalled();
  });

  it('shows validation errors and optionally activates the table', () => {
    const success = vi.fn();
    const activateTable = vi.fn();
    service.validateExcelFile(request, { onSuccess: success, activateTable }).subscribe();
    http.expectOne('/api/files/validate').flush({ d: '<table><tr><td>Inválido</td></tr></table>' });
    expect(formStatus.status()).toBe('error');
    expect(formStatus.errorMessage()).toContain('Inválido');
    expect(activateTable).toHaveBeenCalledOnce();
    expect(success).not.toHaveBeenCalled();
    expect(progress.setLoadingBar).not.toHaveBeenCalledWith('Iniciando importación', 50);
  });

  it('reports and propagates communication errors', () => {
    const errorHandler = vi.fn();
    const success = vi.fn();
    service.validateExcelFile(request, { onSuccess: success }).subscribe({ error: errorHandler });
    http.expectOne('/api/files/validate').flush({}, { status: 500, statusText: 'Server Error' });
    expect(formStatus.status()).toBe('error');
    expect(formStatus.errorMessage()).toBe('Error de comunicación (validate).');
    expect(errorHandler).toHaveBeenCalledOnce();
    expect(success).not.toHaveBeenCalled();
  });

  it('requires and invokes the Bonos Transporte reset before sending', () => {
    const bonos = { ...request, FileType: 'BonosTransporte' };
    const reset = vi.fn();
    service.validateExcelFile(bonos, { resetBonosTransporte: reset }).subscribe();
    expect(reset).toHaveBeenCalledOnce();
    http.expectOne('/api/files/validate').flush({ d: true });

    const errorHandler = vi.fn();
    service.validateExcelFile(bonos).subscribe({ error: errorHandler });
    expect(errorHandler).toHaveBeenCalledOnce();
    http.expectNone('/api/files/validate');
  });
});

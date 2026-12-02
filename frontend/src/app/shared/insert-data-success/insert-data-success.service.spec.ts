import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import Swal from 'sweetalert2';
import { FileDeleteService } from '../file-delete/file-delete.service';
import { FileDownloadService } from '../file-download/file-download.service';
import { FormStatusService } from '../form-status/form-status.service';
import { InsertDataErrorService } from '../insert-data-error/insert-data-error.service';
import { SharedService } from '../shared.service';
import { FormStatus } from '../shared.models';
import { InsertDataSuccessOptions, InsertDataSuccessService } from './insert-data-success.service';

describe('InsertDataSuccessService', () => {
  let service: InsertDataSuccessService;
  let status: FormStatusService;
  let shared: SharedService;
  let http: HttpTestingController;
  let download: FileDownloadService;
  let options: InsertDataSuccessOptions;
  let form: {
    setFormStatus: ReturnType<typeof vi.fn<(status: FormStatus) => void>>;
    enableRetry: ReturnType<typeof vi.fn<() => void>>;
  };
  let progress: {
    setFormStatus: ReturnType<typeof vi.fn<(status: FormStatus) => void>>;
    setLoadingBar: ReturnType<typeof vi.fn<(status: string, value: number) => void>>;
  };

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(), provideHttpClientTesting(), FormStatusService, FileDeleteService,
        FileDownloadService, InsertDataErrorService, InsertDataSuccessService,
      ],
    });
    service = TestBed.inject(InsertDataSuccessService);
    status = TestBed.inject(FormStatusService);
    shared = TestBed.inject(SharedService);
    download = TestBed.inject(FileDownloadService);
    http = TestBed.inject(HttpTestingController);
    form = { setFormStatus: vi.fn<(status: FormStatus) => void>(), enableRetry: vi.fn<() => void>() };
    progress = {
      setFormStatus: vi.fn<(status: FormStatus) => void>(),
      setLoadingBar: vi.fn<(status: string, value: number) => void>(),
    };
    status.setFormTarget(form);
    status.setProgressTarget(progress);
    options = {
      logPage: 'Tiendas Ganadoras',
      uploadData: () => shared.insertData('/api/tiendasganadoras/uploaddata'),
      activateSuccess: vi.fn(),
      activateTable: vi.fn(),
    };
    vi.spyOn(download, 'downloadAndDeleteFile').mockResolvedValue(undefined);
    shared.setCourseFlag(true);
  });

  afterEach(() => {
    http.verify();
    vi.restoreAllMocks();
  });

  it('delegates the insert success callback and preserves its promise', async () => {
    const response = { d: 1, r: 'Resultado' };
    const handler = vi.spyOn(service, 'idOnSuccess');
    await service.insertDataOnSuccess(response, options);
    expect(handler).toHaveBeenCalledExactlyOnceWith(response, options);
    expect(status.status()).toBe('success');
    expect(service.message()).toBe('Resultado');
  });

  it('propagates asynchronous errors from the success callback', async () => {
    await expect(service.insertDataOnSuccess({ d: 6 }, options))
      .rejects.toThrow('La respuesta no incluye la ruta del reporte requerido.');
  });

  it.each([
    [1, 'success', '¡Completado!', 100, false, 'success'],
    [6, 'success', '¡Completado!', 100, true, 'success'],
    [2, 'partial', '¡Carga parcial completada!', 100, true, 'success'],
    [3, 'error', '¡Completado con Errores!', 100, true, 'error'],
    [4, 'error', 'No se cargaron datos.', 100, true, 'error'],
  ] as const)('handles response %s with expected state and download', async (code, state, text, value, downloads, tableType) => {
    await service.idOnSuccess({ d: code, r: 'Resultado', f: 'reporte.xlsx' }, options);
    expect(shared.isImportInProgress()).toBe(false);
    expect(status.status()).toBe(state);
    expect(service.message()).toBe('Resultado');
    expect(progress.setLoadingBar).toHaveBeenCalledWith(text, value);
    expect(tableType === 'success' ? options.activateSuccess : options.activateTable).toHaveBeenCalledOnce();
    expect(download.downloadAndDeleteFile).toHaveBeenCalledTimes(downloads ? 1 : 0);
    if (state === 'error') {
      expect(status.errorMessage()).toBe('Resultado');
    }
  });

  it('accepts a partial success without a second report', async () => {
    await service.idOnSuccess({ d: 2, r: 'Carga parcial' }, options);
    expect(status.status()).toBe('partial');
    expect(service.message()).toBe('Carga parcial');
    expect(download.downloadAndDeleteFile).not.toHaveBeenCalled();
  });

  it('accepts response 3 without a report', async () => {
    await service.idOnSuccess({ d: 3, r: 'Errores' }, options);
    expect(status.status()).toBe('error');
    expect(options.activateTable).toHaveBeenCalledOnce();
    expect(download.downloadAndDeleteFile).not.toHaveBeenCalled();
  });

  it.each([6, 4, 5])('rejects required missing reports for response %s', async (code) => {
    await expect(service.idOnSuccess({ d: code, r: 'Resultado' }, options))
      .rejects.toThrow('La respuesta no incluye la ruta del reporte requerido.');
    expect(download.downloadAndDeleteFile).not.toHaveBeenCalled();
  });

  it('enables retry and optionally downloads on a rejected response', async () => {
    await service.idOnSuccess({ d: false, r: 'Sin importación', f: 'reporte.xlsx' }, options);
    expect(status.status()).toBe('error');
    expect(status.errorMessage()).toBe('Sin importación');
    expect(form.enableRetry).toHaveBeenCalledOnce();
    expect(options.activateTable).toHaveBeenCalledOnce();
    expect(download.downloadAndDeleteFile).toHaveBeenCalledWith('reporte.xlsx');
  });

  it('does not continue the partial upload after cancellation', async () => {
    const alert = vi.spyOn(Swal, 'fire').mockResolvedValue({ isConfirmed: false, isDenied: false, isDismissed: true });
    await service.idOnSuccess({ d: 5, r: 'Incompleto', f: 'reporte.xlsx' }, options);
    expect(status.status()).toBe('error');
    expect(progress.setLoadingBar).toHaveBeenCalledWith('¡Proceso Incompleto!', 90);
    expect(download.downloadAndDeleteFile).toHaveBeenCalledWith('reporte.xlsx');
    expect(alert).toHaveBeenCalledOnce();
    http.expectNone('/api/tiendasganadoras/uploaddata');
  });

  it('renders the confirmation page name as text instead of HTML', async () => {
    const alert = vi.spyOn(Swal, 'fire').mockResolvedValue({ isConfirmed: false, isDenied: false, isDismissed: true });
    await service.idOnSuccess(
      { d: 5, f: 'reporte.xlsx' }, { ...options, logPage: '<img src=x>' },
    );
    const config: unknown = alert.mock.calls[0][0];
    if (!config || typeof config !== 'object' || !('html' in config)
        || !(config.html instanceof HTMLElement)) {
      throw new Error('No se creó el contenido esperado de la confirmación.');
    }
    expect(config.html.querySelector('strong')?.textContent).toBe('<img src=x>');
    expect(config.html.querySelector('img')).toBeNull();
  });

  it('waits for table activation before downloading', async () => {
    let finish!: () => void;
    options.activateSuccess = vi.fn(() => new Promise<void>((resolve) => { finish = resolve; }));
    const operation = service.idOnSuccess({ d: 6, f: 'reporte.xlsx' }, options);
    expect(download.downloadAndDeleteFile).not.toHaveBeenCalled();
    finish();
    await operation;
    expect(download.downloadAndDeleteFile).toHaveBeenCalledOnce();
  });

  it('confirms partial import and handles its response without another download', async () => {
    vi.spyOn(Swal, 'fire').mockResolvedValue({ isConfirmed: true, isDenied: false, isDismissed: false });
    const operation = service.idOnSuccess({ d: 5, r: 'Incompleto', f: 'reporte.xlsx' }, options);
    await vi.waitFor(() => expect(status.status()).toBe('processing'));
    expect(progress.setLoadingBar).toHaveBeenCalledWith('Realizando carga parcial...', 90);
    const request = http.expectOne('/api/tiendasganadoras/uploaddata');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({});
    request.flush({ d: 2, r: 'Carga parcial' });
    await operation;
    expect(status.status()).toBe('partial');
    expect(service.message()).toBe('Carga parcial');
    expect(download.downloadAndDeleteFile).toHaveBeenCalledTimes(1);
  });

  it('displays and propagates errors from the partial upload', async () => {
    vi.spyOn(Swal, 'fire').mockResolvedValue({ isConfirmed: true, isDenied: false, isDismissed: false });
    const operation = service.idOnSuccess({ d: 5, f: 'reporte.xlsx' }, options);
    const rejected = expect(operation).rejects.toMatchObject({ status: 500 });
    await vi.waitFor(() => expect(status.status()).toBe('processing'));
    http.expectOne('/api/tiendasganadoras/uploaddata').flush({}, { status: 500, statusText: 'Error' });
    await rejected;
    expect(status.status()).toBe('error');
    expect(status.errorMessage()).toBe('Error de comunicación (insert).');
    expect(shared.isImportInProgress()).toBe(false);
  });

  it('does not ask for confirmation when downloading the report fails', async () => {
    vi.mocked(download.downloadAndDeleteFile).mockRejectedValue(new Error('Descarga fallida'));
    const alert = vi.spyOn(Swal, 'fire');
    await expect(service.idOnSuccess({ d: 5, f: 'reporte.xlsx' }, options))
      .rejects.toThrow('Descarga fallida');
    expect(alert).not.toHaveBeenCalled();
    http.expectNone('/api/tiendasganadoras/uploaddata');
  });
});

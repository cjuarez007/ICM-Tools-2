import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { FileDeleteService } from '../file-delete/file-delete.service';
import { FormStatusService } from '../form-status/form-status.service';
import { FileDownloadService } from './file-download.service';

describe('FileDownloadService', () => {
  let service: FileDownloadService;
  let formStatus: FormStatusService;
  let http: HttpTestingController;
  let revokeObjectURL: ReturnType<typeof vi.fn>;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(), provideHttpClientTesting(),
        FormStatusService, FileDeleteService, FileDownloadService,
      ],
    });
    service = TestBed.inject(FileDownloadService);
    formStatus = TestBed.inject(FormStatusService);
    http = TestBed.inject(HttpTestingController);
    formStatus.setFormTarget({ setFormStatus: vi.fn() });
    formStatus.setProgressTarget({ setFormStatus: vi.fn(), setLoadingBar: vi.fn() });
    revokeObjectURL = vi.fn();
    vi.stubGlobal('URL', { createObjectURL: vi.fn().mockReturnValue('blob:report'), revokeObjectURL });
  });

  afterEach(() => {
    http.verify();
    vi.restoreAllMocks();
    vi.unstubAllGlobals();
  });

  it('downloads the encoded filename, cleans up and deletes using the original path', async () => {
    const path = 'carpeta\\resultados/reporte #1.xlsx';
    const blob = new Blob(['reporte']);
    let clickedAnchor: HTMLAnchorElement | undefined;
    vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (this: HTMLAnchorElement) {
      clickedAnchor = this;
      expect(document.body.contains(this)).toBe(true);
      expect(this.style.display).toBe('none');
    });

    const download = service.downloadAndDeleteFile(path);
    const request = http.expectOne('/api/files/download?filename=reporte%20%231.xlsx');
    expect(request.request.method).toBe('GET');
    expect(request.request.responseType).toBe('blob');
    http.expectNone('/api/files/delete');
    request.flush(blob);
    await Promise.resolve();

    expect(URL.createObjectURL).toHaveBeenCalledWith(blob);
    expect(clickedAnchor?.download).toBe('reporte #1.xlsx');
    expect(clickedAnchor?.getAttribute('href')).toBe('blob:report');
    expect(document.body.contains(clickedAnchor ?? null)).toBe(false);
    expect(revokeObjectURL).toHaveBeenCalledWith('blob:report');
    const deletion = http.expectOne('/api/files/delete');
    expect(deletion.request.method).toBe('DELETE');
    expect(deletion.request.body).toEqual({ FilePath: path });
    deletion.flush({ d: true });
    await expect(download).resolves.toBeUndefined();
  });

  it.each(['', '   ', 'carpeta/', 'carpeta\\'])('rejects invalid path %j without a request', async (path) => {
    await expect(service.downloadAndDeleteFile(path)).rejects.toThrow();
    http.expectNone((request) => request.url.startsWith('/api/files/'));
  });

  it('propagates download failures without deleting the file', async () => {
    const download = service.downloadAndDeleteFile('reporte.xlsx');
    const rejected = expect(download).rejects.toMatchObject({ status: 500 });
    http.expectOne('/api/files/download?filename=reporte.xlsx')
      .flush(new Blob(['Error']), { status: 500, statusText: 'Error' });
    await rejected;
    http.expectNone('/api/files/delete');
    expect(revokeObjectURL).not.toHaveBeenCalled();
  });

  it('cleans up and does not delete if starting the download fails', async () => {
    vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => {
      throw new Error('No se pudo iniciar la descarga');
    });
    const download = service.downloadAndDeleteFile('reporte.xlsx');
    const rejected = expect(download).rejects.toThrow('No se pudo iniciar la descarga');
    http.expectOne('/api/files/download?filename=reporte.xlsx').flush(new Blob(['reporte']));
    await rejected;
    expect(document.querySelector('a[href="blob:report"]')).toBeNull();
    expect(revokeObjectURL).toHaveBeenCalledWith('blob:report');
    http.expectNone('/api/files/delete');
  });

  it.each(['http', 'rejected'])('shows and propagates %s deletion failures', async (failure) => {
    vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => {});
    const download = service.downloadAndDeleteFile('reporte.xlsx');
    const rejected = expect(download).rejects.toThrow();
    http.expectOne('/api/files/download?filename=reporte.xlsx').flush(new Blob(['reporte']));
    await Promise.resolve();
    const deletion = http.expectOne('/api/files/delete');
    if (failure === 'http') {
      deletion.flush({}, { status: 500, statusText: 'Error' });
    } else {
      deletion.flush({ d: false });
    }
    await rejected;
    expect(formStatus.status()).toBe('error');
    expect(formStatus.errorMessage()).toBe(
      'Error al eliminar el Excel del servidor, favor de comunicarse con soporte.',
    );
  });
});

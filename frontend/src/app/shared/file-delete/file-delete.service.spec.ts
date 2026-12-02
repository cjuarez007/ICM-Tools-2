import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { FileDeleteService } from './file-delete.service';
import { FormStatusService } from '../form-status/form-status.service';

describe('FileDeleteService', () => {
  let service: FileDeleteService;
  let formStatus: FormStatusService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), FormStatusService, FileDeleteService],
    });
    service = TestBed.inject(FileDeleteService);
    formStatus = TestBed.inject(FormStatusService);
    http = TestBed.inject(HttpTestingController);
    formStatus.setFormTarget({ setFormStatus: vi.fn() });
    formStatus.setProgressTarget({ setFormStatus: vi.fn(), setLoadingBar: vi.fn() });
  });

  afterEach(() => http.verify());

  it('sends the path and leaves form state unchanged on success', () => {
    const complete = vi.fn();
    service.deleteFile('TiendasGanadoras\\archivo.xlsx').subscribe({ complete });
    const request = http.expectOne('/api/files/delete');
    expect(request.request.method).toBe('DELETE');
    expect(request.request.body).toEqual({ FilePath: 'TiendasGanadoras\\archivo.xlsx' });
    request.flush({ d: true });
    expect(complete).toHaveBeenCalledOnce();
    expect(formStatus.status()).toBeNull();
  });

  it.each(['http', 'rejected'])('shows and propagates %s deletion failures', (failure) => {
    const error = vi.fn();
    formStatus.setErrorDetail('Mensaje anterior');
    service.deleteFile('archivo.xlsx').subscribe({ error });
    const request = http.expectOne('/api/files/delete');
    if (failure === 'http') {
      request.flush({}, { status: 500, statusText: 'Error' });
    } else {
      request.flush({ d: false });
    }
    expect(error).toHaveBeenCalledOnce();
    expect(formStatus.status()).toBe('error');
    expect(formStatus.errorMessage()).toBe(
      'Error al eliminar el Excel del servidor, favor de comunicarse con soporte.',
    );
    expect(formStatus.errorDetail()).toBe('');
  });
});

import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { FileDeleteService } from '../file-delete/file-delete.service';
import { FormStatusService } from '../form-status/form-status.service';
import { InsertDataCompletionService } from './insert-data-completion.service';

describe('InsertDataCompletionService', () => {
  let service: InsertDataCompletionService;
  let status: FormStatusService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(), provideHttpClientTesting(), FormStatusService,
        FileDeleteService, InsertDataCompletionService,
      ],
    });
    service = TestBed.inject(InsertDataCompletionService);
    status = TestBed.inject(FormStatusService);
    http = TestBed.inject(HttpTestingController);
    status.setFormTarget({ setFormStatus: vi.fn() });
    status.setProgressTarget({ setFormStatus: vi.fn(), setLoadingBar: vi.fn() });
  });

  afterEach(() => http.verify());

  it('deletes the uploaded file for the given module and extension on subscription', () => {
    const request = { FileType: 'TiendasGanadoras', Extension: '.xlsx' };
    const operation = service.insertDataOnComplete(request);
    http.expectNone('/api/files/deleteuploaded');
    const complete = vi.fn();
    operation.subscribe({ complete });
    const deletion = http.expectOne('/api/files/deleteuploaded');
    expect(deletion.request.method).toBe('DELETE');
    expect(deletion.request.body).toEqual(request);
    deletion.flush({ d: true });
    expect(complete).toHaveBeenCalledOnce();
    expect(status.status()).toBeNull();
  });

  it.each(['http', 'rejected'])('shows and propagates %s deletion failures', (failure) => {
    const error = vi.fn();
    service.insertDataOnComplete({ FileType: 'TiendasGanadoras', Extension: '.csv' })
      .subscribe({ error });
    const deletion = http.expectOne('/api/files/deleteuploaded');
    if (failure === 'http') {
      deletion.flush({}, { status: 401, statusText: 'Unauthorized' });
    } else {
      deletion.flush({ d: false });
    }
    expect(error).toHaveBeenCalledOnce();
    expect(status.status()).toBe('error');
    expect(status.errorMessage()).toBe(
      'Error al eliminar el Excel del servidor, favor de comunicarse con soporte.',
    );
  });
});

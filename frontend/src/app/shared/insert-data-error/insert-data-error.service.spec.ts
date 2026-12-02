import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { FormStatusService } from '../form-status/form-status.service';
import { SharedService } from '../shared.service';
import { InsertDataErrorService } from './insert-data-error.service';

describe('InsertDataErrorService', () => {
  let service: InsertDataErrorService;
  let shared: SharedService;
  let status: FormStatusService;
  const form = { setFormStatus: vi.fn() };
  const progress = { setFormStatus: vi.fn(), setLoadingBar: vi.fn() };

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), FormStatusService, InsertDataErrorService],
    });
    service = TestBed.inject(InsertDataErrorService);
    shared = TestBed.inject(SharedService);
    status = TestBed.inject(FormStatusService);
    form.setFormStatus.mockClear();
    progress.setFormStatus.mockClear();
    status.setFormTarget(form);
    status.setProgressTarget(progress);
  });

  it('clears the import flag and displays the insertion communication error', () => {
    shared.setCourseFlag(true);
    status.setErrorDetail('Detalle anterior');
    service.idOnError();

    expect(shared.isImportInProgress()).toBe(false);
    expect(status.status()).toBe('error');
    expect(form.setFormStatus).toHaveBeenCalledWith('error');
    expect(progress.setFormStatus).toHaveBeenCalledWith('error');
    expect(status.errorMessage()).toBe('Error de comunicación (insert).');
    expect(status.errorDetail()).toBe('');
  });

  it('delegates the insert error callback to the shared handler', () => {
    const handler = vi.spyOn(service, 'idOnError');
    shared.setCourseFlag(true);
    service.insertDataOnError({ status: 500 });
    expect(handler).toHaveBeenCalledOnce();
    expect(shared.isImportInProgress()).toBe(false);
    expect(status.errorMessage()).toBe('Error de comunicación (insert).');
  });

  it('surfaces missing form targets after clearing the import flag', () => {
    shared.setCourseFlag(true);
    status.setFormTarget(undefined);
    expect(() => service.idOnError()).toThrow('El formulario de importación no está disponible.');
    expect(shared.isImportInProgress()).toBe(false);
  });
});

import { FormStatusService } from './form-status.service';

describe('FormStatusService', () => {
  it('coordinates form state and progress without sharing state between screens', () => {
    const first = new FormStatusService();
    const second = new FormStatusService();
    const form = { setFormStatus: vi.fn() };
    const progress = { setFormStatus: vi.fn(), setLoadingBar: vi.fn() };
    first.setFormTarget(form);
    first.setProgressTarget(progress);

    first.setFormStatus('processing');
    first.setLoadingBar('Insertando datos...', 75);

    expect(form.setFormStatus).toHaveBeenCalledWith('processing');
    expect(progress.setFormStatus).toHaveBeenCalledWith('processing');
    expect(progress.setLoadingBar).toHaveBeenCalledWith('Insertando datos...', 75);
    expect(first.status()).toBe('processing');
    expect(second.status()).toBeNull();
  });

  it('reports unavailable targets without changing state', () => {
    const service = new FormStatusService();
    expect(() => service.setFormStatus('error')).toThrow();
    expect(() => service.setLoadingBar('Procesando', 50)).toThrow();
    expect(service.status()).toBeNull();
  });

  it('updates consultation forms without a progress bar', () => {
    const service = new FormStatusService();
    const form = { setFormStatus: vi.fn() };
    service.setFormTarget(form);

    service.setFormStatus('processing');
    service.setFormStatus('success');

    expect(form.setFormStatus).toHaveBeenLastCalledWith('success');
    expect(service.status()).toBe('success');
    expect(() => service.setLoadingBar('Procesando', 50)).toThrow();
  });
});

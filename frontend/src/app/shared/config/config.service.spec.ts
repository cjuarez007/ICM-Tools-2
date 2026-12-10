import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ConfigService } from './config.service';

describe('ConfigService', () => {
  let service: ConfigService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(ConfigService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('loads the development API URL for shared use', async () => {
    expect(() => service.apiUrl).toThrow();
    const loading = service.load();
    http.expectOne('config/config.json').flush({
      apiUrlDev: 'http://localhost:4200/',
      apiUrlQA: 'http://qa.example/',
      apiUrlPrd: 'http://production.example/',
    });
    await loading;
    expect(service.apiUrl).toBe('http://localhost:4200/');
    expect(TestBed.inject(ConfigService)).toBe(service);
  });

  it('rejects invalid configuration', async () => {
    const loading = service.load();
    http.expectOne('config/config.json').flush({ apiUrlDev: ' ' });
    await expect(loading).rejects.toThrow('apiUrlDev valida');
    expect(() => service.apiUrl).toThrow();
  });

  it('propagates configuration request failures', async () => {
    const loading = service.load();
    http.expectOne('config/config.json').flush(
      'Error',
      { status: 500, statusText: 'Server Error' },
    );
    await expect(loading).rejects.toMatchObject({ status: 500 });
  });
});

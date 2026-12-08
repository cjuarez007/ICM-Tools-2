import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ConfigService } from '../../../shared/config/config.service';
import { LoginService } from './login.service';

describe('LoginService', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), LoginService],
    });
  });

  afterEach(() => TestBed.inject(HttpTestingController).verify());

  it('uses the current configured URL with or without a trailing slash', async () => {
    const config = TestBed.inject(ConfigService);
    const service = TestBed.inject(LoginService);
    const http = TestBed.inject(HttpTestingController);

    let loading = config.load();
    http.expectOne('config/config.json').flush({ apiUrlDev: 'http://localhost:4200/' });
    await loading;
    service.createSession().subscribe();
    http.expectOne('http://localhost:4200/api/login').flush(null);

    loading = config.load();
    http.expectOne('config/config.json').flush({ apiUrlDev: 'http://localhost:8080' });
    await loading;
    service.createSession().subscribe();
    http.expectOne('http://localhost:8080/api/login').flush(null);
  });
});

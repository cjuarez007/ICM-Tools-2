import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { ConfigService } from '../../../shared/config/config.service';
import { Login } from './login';

describe('Login', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Login],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    }).compileComponents();
    const loading = TestBed.inject(ConfigService).load();
    TestBed.inject(HttpTestingController).expectOne('config/config.json').flush({
      apiUrlDev: 'http://localhost:4200/',
      apiUrlQA: 'http://qa.example/',
      apiUrlPrd: 'http://production.example/',
    });
    await loading;
  });

  afterEach(() => TestBed.inject(HttpTestingController).verify());

  it('creates the session before enabling navigation to home', () => {
    const fixture = TestBed.createComponent(Login);
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    expect(fixture.componentInstance.apiUrl).toBe('http://localhost:4200/');
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('En construccion');
    expect(fixture.nativeElement.querySelector('button').disabled).toBe(true);
    fixture.componentInstance.irAInicio();
    expect(navigate).not.toHaveBeenCalled();

    const request = TestBed.inject(HttpTestingController).expectOne('http://localhost:4200/api/login');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({});
    request.flush(null, { status: 204, statusText: 'No Content' });
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('button').disabled).toBe(false);
    fixture.nativeElement.querySelector('button').click();
    expect(navigate).toHaveBeenCalledWith('/home');
  });

  it('shows an error and prevents navigation when session creation fails', () => {
    const fixture = TestBed.createComponent(Login);
    fixture.detectChanges();
    TestBed.inject(HttpTestingController).expectOne('http://localhost:4200/api/login')
      .flush({}, { status: 404, statusText: 'Not Found' });
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[role=alert]').textContent).toContain('dev o qa');
    expect(fixture.nativeElement.querySelector('button').disabled).toBe(true);
  });
});

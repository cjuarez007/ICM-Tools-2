import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideNoopAnimations } from '@angular/platform-browser/animations';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { MainModule } from '../main-module';

describe('MainLayout', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [MainModule],
      providers: [provideRouter([]), provideNoopAnimations(), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
  });
  afterEach(() => TestBed.inject(HttpTestingController).verify());

  it('keeps the header and navigation when changing pages', async () => {
    const harness = await RouterTestingHarness.create('/Enfoque');
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('/shared/societies').flush([]);
    const root = harness.routeNativeElement!;
    const header = root.querySelector('component-encabezado');
    expect(header).not.toBeNull();
    expect(root.querySelector('.menu__titulo')?.textContent?.trim()).toBe('Enfoque');
    expect(root.querySelector('label[for="archivo-tienda"]')?.textContent).toContain('Archivo de Enfoque');

    await harness.navigateByUrl('/EmpleadosLideres');
    http.expectOne('/shared/societies').flush([]);
    expect(root.querySelector('component-encabezado')).toBe(header);
    expect(root.querySelector('.menu__titulo')?.textContent?.trim()).toBe('Empleados Lideres');
    expect(root.querySelector('a[href="/Enfoque"]')).not.toBeNull();
    expect(root.querySelector('label[for="archivo-tienda"]')?.textContent).toContain('Archivo de Empleados Líderes');
  });

  it('shows the Tiendas upload panel after access is granted and removes it on Home', async () => {
    const harness = await RouterTestingHarness.create('/TiendasGanadoras');
    const root = harness.routeNativeElement!;
    expect(root.querySelector('.upload-panel')).toBeNull();
    TestBed.inject(HttpTestingController).expectOne('/api/tiendasganadoras/access').flush({ loginPage: '/login' });
    harness.detectChanges();
    expect(root.querySelector('label[for="archivo-tienda"]')?.textContent).toContain('Archivo de Tiendas Ganadoras');
    await harness.navigateByUrl('/home');
    expect(root.querySelector('component-panel-carga')).toBeNull();
  });
});

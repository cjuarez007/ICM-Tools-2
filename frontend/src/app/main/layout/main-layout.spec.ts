import { TestBed } from '@angular/core/testing';
import { provideNoopAnimations } from '@angular/platform-browser/animations';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { MainModule } from '../main-module';

describe('MainLayout', () => {
  it('keeps the header and navigation when changing pages', async () => {
    await TestBed.configureTestingModule({
      imports: [MainModule],
      providers: [provideRouter([]), provideNoopAnimations()],
    }).compileComponents();

    const harness = await RouterTestingHarness.create('/Enfoque');
    const root = harness.routeNativeElement!;
    expect(root.querySelector('app-encabezado')).not.toBeNull();
    expect(root.querySelector('.menu__titulo')?.textContent?.trim()).toBe('Enfoque');
    expect(root.querySelector('.upload-panel__header h1')?.textContent?.trim())
      .toBe('Seleccione filtros y archivo a cargar');

    await harness.navigateByUrl('/EmpleadosLideres');
    expect(root.querySelector('app-encabezado')).not.toBeNull();
    expect(root.querySelector('.menu__titulo')?.textContent?.trim()).toBe('Empleados Lideres');
    expect(root.querySelector('a[href="/Enfoque"]')).not.toBeNull();
    expect(root.querySelector('component-panel-carga')).toBeNull();
  });

  it('only displays the upload panel on Enfoque', async () => {
    await TestBed.configureTestingModule({
      imports: [MainModule],
      providers: [provideRouter([]), provideNoopAnimations()],
    }).compileComponents();

    const harness = await RouterTestingHarness.create('/Enfoque');
    expect(harness.routeNativeElement?.querySelector('component-panel-carga')).not.toBeNull();

    const pages = TestBed.inject(Router).config[0].children ?? [];
    for (const page of pages) {
      if (page.component && page.path && page.path !== 'Enfoque') {
        await harness.navigateByUrl(`/${page.path}`);
        expect(harness.routeNativeElement?.querySelector('component-panel-carga')).toBeNull();
      }
    }
  });
});

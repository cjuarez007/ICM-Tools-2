import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { MainModule } from '../main-module';

describe('Menú de documentación', () => {
  it('muestra la guía de la pantalla activa y oculta las acciones si no hay guía', async () => {
    TestBed.configureTestingModule({
      imports: [MainModule],
      providers: [
        provideRouter([]), provideHttpClient(), provideHttpClientTesting(),
      ],
    });
    const harness = await RouterTestingHarness.create('/MultiTiendaFijoEntrada/documentacion');
    const boton = () => harness.routeNativeElement?.querySelector('[aria-label="Documentación"]');
    expect(boton()?.getAttribute('aria-current')).toBe('page');
    expect(harness.routeNativeElement?.querySelector('#modulo')?.textContent).toContain('MultiTienda Fijo Entrada');

    await harness.navigateByUrl('/BonosTransporte');
    expect(boton()).toBeNull();
  });
});

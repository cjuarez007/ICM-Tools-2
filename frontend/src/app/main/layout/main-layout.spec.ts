import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { MainModule } from '../main-module';
import { MainLayout } from './main-layout';

@Component({ template: '' })
class PaginaStub {}

describe('MainLayout: navegación de excepciones', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [MainModule],
      providers: [provideRouter([])],
    }).compileComponents();
    TestBed.inject(Router).resetConfig([{
      path: '',
      component: MainLayout,
      children: [
        { path: 'home', component: PaginaStub, title: 'Home' },
        { path: 'Enfoque', component: PaginaStub, title: 'Enfoque' },
        { path: 'ExceptionsUpload', component: PaginaStub, title: 'Carga de Excepciones' },
        { path: 'ExceptionsReportHistory', component: PaginaStub, title: 'Historial' },
        { path: 'ExceptionsConfiguration', component: PaginaStub, title: 'Configuración' },
      ],
    }]);
  });

  it('navega entre las tres pantallas e identifica la ruta activa', async () => {
    const harness = await RouterTestingHarness.create('/ExceptionsUpload');
    const router = TestBed.inject(Router);
    const menu: HTMLElement = harness.fixture.nativeElement.querySelector('component-menu');

    for (const [ruta, etiqueta] of [
      ['/ExceptionsUpload', 'Carga'],
      ['/ExceptionsReportHistory', 'Historial'],
      ['/ExceptionsConfiguration', 'Configuración'],
      ['/ExceptionsUpload', 'Carga'],
    ]) {
      const enlaces = Array.from(menu.querySelectorAll<HTMLAnchorElement>('a.menu__accion'));
      expect(enlaces.map((enlace) => enlace.textContent?.trim())).toEqual([
        'Carga', 'Historial', 'Configuración',
      ]);
      expect(Array.from(menu.querySelectorAll('.menu__accion')).map((accion) => accion.textContent?.trim()))
        .toEqual(['Carga', 'Historial', 'Configuración', 'Documentación']);
      const enlace = enlaces.find((opcion) => opcion.textContent?.trim() === etiqueta);
      expect(enlace).toBeDefined();
      enlace!.click();
      await harness.fixture.whenStable();
      harness.detectChanges();

      expect(router.url).toBe(ruta);
      expect(menu.querySelectorAll('[aria-current="page"]').length).toBe(1);
      expect(menu.querySelector('[aria-current="page"]')?.textContent?.trim()).toBe(etiqueta);
      expect(menu.querySelector('.menu__accion--activa')?.textContent?.trim()).toBe(etiqueta);
    }
  });

  it('mantiene las acciones originales fuera de excepciones y las oculta en home', async () => {
    const harness = await RouterTestingHarness.create('/Enfoque');
    const menu: HTMLElement = harness.fixture.nativeElement.querySelector('component-menu');
    expect(Array.from(menu.querySelectorAll('.menu__accion')).map((accion) => accion.textContent?.trim()))
      .toEqual(['Carga', 'Documentación']);
    expect(menu.querySelector('a.menu__accion')).toBeNull();

    await harness.navigateByUrl('/home');
    expect(menu.querySelectorAll('.menu__accion').length).toBe(0);

    await harness.navigateByUrl('/ExceptionsConfiguration');
    expect(menu.querySelectorAll('a.menu__accion').length).toBe(3);
    await harness.navigateByUrl('/Enfoque');
    expect(menu.querySelectorAll('button.menu__accion').length).toBe(2);
  });

  it('mantiene activa la pantalla con parámetros en la URL', async () => {
    const harness = await RouterTestingHarness.create('/ExceptionsUpload?origen=prueba#panel');
    const activo: HTMLElement = harness.fixture.nativeElement.querySelector(
      'component-menu [aria-current="page"]',
    );
    expect(activo?.textContent?.trim()).toBe('Carga');
  });
});

describe('MainLayout: rutas reales de excepciones', () => {
  it('abre cada pantalla desde el menú', async () => {
    await TestBed.configureTestingModule({
      imports: [MainModule],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    const harness = await RouterTestingHarness.create('/ExceptionsUpload');
    const menu: HTMLElement = harness.fixture.nativeElement.querySelector('component-menu');
    const lateral: HTMLElement = harness.fixture.nativeElement.querySelector('#menu-modulos');
    const rutasLaterales = Array.from(lateral.querySelectorAll<HTMLAnchorElement>('a.modulos__enlace'))
      .map((enlace) => enlace.getAttribute('href'));
    expect(rutasLaterales).toContain('/ExceptionsUpload');
    expect(rutasLaterales).toContain('/Enfoque');
    expect(rutasLaterales).not.toContain('/ExceptionsReportHistory');
    expect(rutasLaterales).not.toContain('/ExceptionsConfiguration');
    expect(harness.fixture.nativeElement.querySelector('app-exceptions-upload')).not.toBeNull();

    for (const [etiqueta, selector] of [
      ['Historial', 'app-exceptions-report-history'],
      ['Configuración', 'app-exceptions-configuration'],
      ['Carga', 'app-exceptions-upload'],
    ]) {
      const enlace = Array.from(menu.querySelectorAll<HTMLAnchorElement>('a.menu__accion'))
        .find((opcion) => opcion.textContent?.trim() === etiqueta);
      expect(enlace).toBeDefined();
      enlace!.click();
      await harness.fixture.whenStable();
      harness.detectChanges();
      expect(harness.fixture.nativeElement.querySelector(selector)).not.toBeNull();
    }
  });
});

import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import type { Type } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { FileDownloadService } from '../../../shared/file-download/file-download.service';
import { MainModule } from '../../main-module';
import { MttvEntradaEnfoque } from '../mttv-entrada-enfoque/mttv-entrada-enfoque';
import { Enfoque } from './enfoque';

const pantallas: [string, Type<Enfoque | MttvEntradaEnfoque>, string][] = [
  ['enfoque', Enfoque, 'insertar'],
  ['mttventradaenfoque', MttvEntradaEnfoque, 'insertdata'],
];
const tablaExitosa = '<table><thead><tr><th>Estatus</th><th>Mensaje</th></tr></thead><tbody><tr><td>Ejecución Completada Exitosamente</td><td>Se ejecutó correctamente el proceso externo</td></tr></tbody></table>';
const tablaParcial = '<table><thead><tr><th>Estatus</th><th>Mensaje</th></tr></thead><tbody><tr><td>Ejecución Parcial Completada</td><td>Por favor revisa el archivo anexo de errores.</td></tr></tbody></table>';
const tablaProblemas = '<table><thead><tr><th>Problema</th><th>Detalles</th></tr></thead><tbody><tr><td>Error al ejecutar el proceso de importación</td><td>No se encontró información válida para importar</td></tr></tbody></table>';

describe.each(pantallas)('Validación e importación de %s', (ruta, pantalla, insertar) => {
  const parcial = pantalla === Enfoque
    ? tablaParcial.replace('<tbody>', '<tbody><tr><td>Cantidad de registros</td><td>Enviados: 7, Insertados: 6, Inválidos: 1.</td></tr>')
    : tablaParcial;
  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [MainModule],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
  });

  it('no crea una sesión ni reintenta la petición si el servidor responde 401', () => {
    const fixture = TestBed.createComponent(pantalla);
    const http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
    const noAutorizado = { status: 401, statusText: 'Unauthorized' };
    if (pantalla === Enfoque) {
      http.expectOne('/api/shared/societies').flush(null, noAutorizado);
      fixture.detectChanges();
      expect(fixture.nativeElement.textContent).toContain('No se pudieron cargar las sociedades.');
    } else {
      fixture.componentInstance.subirArchivo(new File(['datos'], 'entrada.csv'));
      http.expectOne(`/api/${ruta}/uploadfile`).flush(null, noAutorizado);
      expect(fixture.componentInstance.formStatus.errorMessage()).toContain('Inicia sesión');
    }
    http.expectNone('/api/login');
    http.verify();
  });

  function importar(d: number, f: string, fallaDescarga = false) {
    const fixture = TestBed.createComponent(pantalla);
    const component = fixture.componentInstance;
    const descarga = vi.spyOn(fixture.debugElement.injector.get(FileDownloadService), 'downloadAndDeleteFile')
      .mockResolvedValue(undefined);
    if (fallaDescarga) descarga.mockRejectedValueOnce(new Error('Descarga fallida'));
    const http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
    if (pantalla === Enfoque) http.expectOne('/api/shared/societies').flush([]);
    component.subirArchivo(new File(['datos'], 'entrada.csv'));
    http.expectOne(`/api/${ruta}/uploadfile`).flush({ d: true });
    http.expectOne('/api/files/checkexists').flush({ d: true });
    http.expectOne(`/api/${ruta}/validate`).flush({ d: true });
    http.expectOne(`/api/${ruta}/${insertar}`).flush({ d, f, r: d === 1 ? tablaExitosa : d === 2 ? parcial : tablaProblemas });
    http.verify();
    return { component, descarga, fixture };
  }

  it.each([
    [{ d: tablaProblemas, m: 'No se pudo validar el archivo.' }, tablaProblemas],
    [{ d: tablaProblemas, m: 'Datos incompletos' }, `Datos incompletos<br>${tablaProblemas}`],
    [{ d: false, m: 'Archivo vacío.' }, 'Archivo vacío.'],
    [{ d: false }, 'No se pudo validar el archivo.'],
  ] as const)('presenta la respuesta de validación %j sin importar', (respuesta, esperado) => {
    const fixture = TestBed.createComponent(pantalla);
    const component = fixture.componentInstance;
    const http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
    if (pantalla === Enfoque) http.expectOne('/api/shared/societies').flush([]);
    component.subirArchivo(new File(['datos'], 'entrada.csv'));
    http.expectOne(`/api/${ruta}/uploadfile`).flush({ d: true });
    http.expectOne('/api/files/checkexists').flush({ d: true });
    http.expectOne(`/api/${ruta}/validate`).flush(respuesta);
    expect(component.formStatus.errorMessage()).toBe(esperado);
    http.verify();
  });

  it('muestra la indicación inicial y habilita la importación solo al elegir un archivo válido', () => {
    const fixture = TestBed.createComponent(pantalla);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    if (pantalla === Enfoque) http.expectOne('/api/shared/societies').flush([]);
    const root: HTMLElement = fixture.nativeElement;
    const aviso = 'Seleccione filtros y archivo para la carga.';
    const boton = root.querySelector<HTMLButtonElement>('.import-button')!;
    expect(root.textContent).toContain(aviso);
    expect(boton.disabled).toBe(true);
    const input = root.querySelector<HTMLInputElement>('input[type=file]')!;
    const archivo = new File(['datos'], 'entrada.csv');
    Object.defineProperty(input, 'files', { value: { item: () => archivo } });
    input.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    expect(boton.disabled).toBe(false);
    expect(root.textContent).toContain(aviso);
    boton.click();
    fixture.detectChanges();
    expect(boton.disabled).toBe(true);
    expect(root.textContent).not.toContain(aviso);
    http.expectOne(`/api/${ruta}/uploadfile`).flush({ d: false });
    http.verify();
  });

  it('rechaza un archivo de 0 bytes al seleccionarlo sin enviarlo al servidor', () => {
    const fixture = TestBed.createComponent(pantalla);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    if (pantalla === Enfoque) http.expectOne('/api/shared/societies').flush([]);
    const root: HTMLElement = fixture.nativeElement;
    const input = root.querySelector<HTMLInputElement>('input[type=file]')!;
    const archivo = new File([], 'vacio.csv');
    Object.defineProperty(input, 'files', { value: { item: () => archivo } });
    input.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    expect(root.textContent).toContain('El archivo no puede estar vacío.');
    const importar = root.querySelector<HTMLButtonElement>('.import-button')!;
    expect(importar.disabled).toBe(true);
    importar.click();
    http.verify();
  });

  it('muestra los controles y el contador en la tabla Listo', async () => {
    const { fixture } = importar(1, '');
    fixture.detectChanges();
    const panel: HTMLElement = fixture.nativeElement.querySelector('.resultado-carga');
    await vi.waitFor(() => expect(panel.querySelector('.buttons-excel')).not.toBeNull(), { timeout: 5000 });
    expect(panel.querySelector('.buttons-copy')).not.toBeNull();
    expect(panel.querySelector('input[type="search"]')).not.toBeNull();
    expect(panel.querySelector('.dt-info')?.textContent).toContain('Mostrando de 1 a 1 de 1 registros');
    expect(panel.textContent).toContain('Ejecución Completada Exitosamente');
  });

  it.each([
    [1, tablaExitosa],
    [2, parcial],
    [3, tablaProblemas],
    [0, tablaProblemas],
  ] as const)('muestra el resultado %i enviado por el servidor', (codigo, esperado) => {
    const { component } = importar(codigo, '');
    expect(codigo === 1 || codigo === 2 ? component.mensaje() : component.formStatus.errorMessage()).toBe(esperado);
  });

  it('muestra la tabla de problemas con controles y contador cuando no hay datos válidos', async () => {
    const { fixture } = importar(pantalla === Enfoque ? 0 : 3, '');
    fixture.detectChanges();
    const panel: HTMLElement = fixture.nativeElement.querySelector('.resultado-carga--error');
    await vi.waitFor(() => expect(panel.querySelector('.buttons-excel')).not.toBeNull(), { timeout: 5000 });
    expect(panel.querySelector('.buttons-copy')).not.toBeNull();
    expect(panel.querySelector('input[type="search"]')).not.toBeNull();
    expect(panel.querySelector('.dt-info')?.textContent).toContain('Mostrando de 1 a 1 de 1 registros');
    expect(panel.textContent).toContain('No se encontró información válida para importar');
  });

  it.each([
    [0, 'Insertando datos... 75%', '75'],
    [3, '¡Completado con Errores! 100%', '100'],
    [4, 'No se cargaron datos. 100%', '100'],
  ] as const)('conserva el mensaje y progreso del legado para el error %i', (codigo, texto, porcentaje) => {
    const { fixture } = importar(codigo, '');
    fixture.detectChanges();
    const root: HTMLElement = fixture.nativeElement;
    const barra = root.querySelector('[role="progressbar"].loading-bar--error');
    expect(barra?.textContent?.trim()).toBe(texto);
    expect(barra?.getAttribute('aria-valuenow')).toBe(porcentaje);
  });

  it('descarga una vez el reporte de la carga parcial sin clic', async () => {
    const { component, descarga, fixture } = importar(2, 'rechazos.xlsx');
    expect(descarga).toHaveBeenCalledExactlyOnceWith('rechazos.xlsx');
    await Promise.resolve();
    expect(component.archivoResultado()).toBe('');
    expect(component.formStatus.status()).toBe('partial');
    fixture.detectChanges();
    const panel: HTMLElement = fixture.nativeElement.querySelector('.resultado-carga--parcial');
    await vi.waitFor(() => expect(panel.querySelector('.buttons-excel')?.textContent).toContain('Exportar'), { timeout: 5000 });
    expect(panel.querySelector('.buttons-copy')?.textContent).toContain('Copiar');
    expect(panel.querySelectorAll('tbody tr')).toHaveLength(pantalla === Enfoque ? 2 : 1);
    if (pantalla === Enfoque) expect(panel.querySelector('tbody tr')?.textContent).toContain('Enviados: 7, Insertados: 6, Inválidos: 1.');
    else expect(panel.textContent).not.toContain('Cantidad de registros');
    expect(panel.textContent).toContain('Ejecución Parcial Completada');
    const filas = pantalla === Enfoque ? 2 : 1;
    expect(panel.querySelector('.dt-info')?.textContent).toContain(`Mostrando de 1 a ${filas} de ${filas} registros`);
  });

  it.each([[1, 'reporte.xlsx'], [2, '']] as const)('no descarga con respuesta %i y archivo "%s"', (d, f) => {
    expect(importar(d, f).descarga).not.toHaveBeenCalled();
  });

  it('permite reintentar la descarga fallida sin repetir la carga', async () => {
    const { component, descarga } = importar(2, 'rechazos.xlsx', true);
    await Promise.resolve();
    expect(component.cargando()).toBe(false);
    expect(component.archivoResultado()).toBe('rechazos.xlsx');
    await component.descargarResultado();
    expect(descarga).toHaveBeenCalledTimes(2);
    expect(component.archivoResultado()).toBe('');
  });
});

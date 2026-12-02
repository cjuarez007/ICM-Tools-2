import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import { PanelCarga } from '../../components/panel-carga/panel-carga';
import { provideNoopAnimations } from '@angular/platform-browser/animations';
import { provideRouter } from '@angular/router';
import { MainModule } from '../../main-module';
import { Enfoque } from './enfoque';

describe('Enfoque', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [MainModule],
      providers: [provideRouter([]), provideNoopAnimations(), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
  });

  function createEnfoque() {
    const fixture = TestBed.createComponent(Enfoque);
    fixture.detectChanges();
    TestBed.inject(HttpTestingController).expectOne('/shared/societies').flush([]);
    return fixture;
  }

  it('sube, valida e importa antes de mostrar éxito', async () => {
    const fixture = createEnfoque();
    fixture.detectChanges();
    const root: HTMLElement = fixture.nativeElement;
    const file = new File(['IDStore,Date,Value'], 'enfoque.csv', { type: 'text/csv' });
    const input = root.querySelector<HTMLInputElement>('input[type="file"]')!;
    const button = root.querySelector<HTMLButtonElement>('.import-button')!;
    Object.defineProperty(input, 'files', { configurable: true, value: { item: () => file } });
    input.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    button.click();
    fixture.detectChanges();

    const http = TestBed.inject(HttpTestingController);
    const request = http.expectOne('/api/files/upload');
    expect(request.request.method).toBe('POST');
    const form = request.request.body as FormData;
    expect(form.get('file')).toBe(file);
    expect(form.get('fileType')).toBe('Enfoque');
    expect(button.disabled).toBe(true);
    request.flush({ d: true, m: 'Enfoque.csv' });
    const check = http.expectOne('/api/files/checkexists');
    expect(check.request.body).toEqual({ FileType: 'Enfoque', Extension: '.csv' });
    check.flush({ d: true });
    const validation = http.expectOne('/api/files/validate');
    expect(validation.request.body.columns).toEqual(['IDStore', 'Date', 'Value']);
    expect(validation.request.body.types).toEqual(['String', 'Date', 'String']);
    expect(validation.request.body.nulleable_columns).toEqual([]);
    fixture.detectChanges();
    expect(button.disabled).toBe(true);
    expect(root.textContent).not.toContain('validado correctamente');
    validation.flush({ d: true });
    fixture.detectChanges();
    expect(button.disabled).toBe(true);
    const csrf = http.expectOne('/api/enfoque/csrf');
    csrf.flush({ token: 'token-prueba' });
    const importacion = http.expectOne('/api/enfoque/insertar');
    expect(importacion.request.body).toEqual({
      FileType: 'Enfoque', Extension: '.csv', Society: '', PersonnelDivision: '',
    });
    expect(importacion.request.headers.get('X-XSRF-Token')).toBe('token-prueba');
    expect(button.disabled).toBe(true);
    importacion.flush({ d: 1, r: 'Importación completa' });
    fixture.detectChanges();
    expect(button.disabled).toBe(false);
    const panel = root.querySelector('.carga-exitosa')!;
    expect(panel.querySelector('h2')?.textContent).toBe('Confirmación de Carga Exitosa de Enfoque');
    expect(panel.querySelector('.resultado-badge')?.textContent).toContain('Listo');
    expect(Array.from(panel.querySelectorAll('th'), th => th.textContent)).toEqual(['Estatus', 'Mensaje']);
    expect(panel.querySelector('tbody')?.textContent).toContain('Carga de Enfoque.');
    await vi.dynamicImportSettled();
    await vi.waitFor(() => {
      expect(panel.querySelector('.dt-info')?.textContent).toContain('1 de 1 registros');
      expect(panel.querySelector('.dt-paging')?.textContent).toContain('Última');
    });
    http.verify();
  });

  it('muestra la barra de progreso con los hitos de la carga y la marca en error al fallar', () => {
    const fixture = createEnfoque();
    fixture.detectChanges();
    const root: HTMLElement = fixture.nativeElement;
    const input = root.querySelector<HTMLInputElement>('input[type="file"]')!;
    const button = root.querySelector<HTMLButtonElement>('.import-button')!;
    const http = TestBed.inject(HttpTestingController);
    Object.defineProperty(input, 'files', {
      configurable: true, value: { item: () => new File(['datos'], 'enfoque.csv') },
    });
    input.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    expect(root.querySelector('[role="progressbar"]')).toBeNull();

    button.click();
    fixture.detectChanges();
    const status = root.querySelector<HTMLElement>('footer [role="progressbar"]')!;
    const bar = () => status.querySelector<HTMLElement>('.upload-panel__progress-fill')!;
    expect(root.querySelector('.import-status__alert')?.textContent).toContain('no actualice la página');
    expect(root.querySelectorAll('[role="progressbar"]').length).toBe(1);
    expect(status.textContent).toContain('Subiendo archivo... 10%');
    expect(bar().style.width).toBe('10%');

    http.expectOne('/api/files/upload').flush({ d: true });
    fixture.detectChanges();
    expect(status.textContent).toContain('Verificando archivo... 25%');

    http.expectOne('/api/files/checkexists').flush({ d: true });
    fixture.detectChanges();
    expect(status.textContent).toContain('Validando formato de Excel 50%');

    http.expectOne('/api/files/validate').flush({ d: true });
    http.expectOne('/api/enfoque/csrf').flush({ token: 'token-prueba' });
    fixture.detectChanges();
    expect(status.textContent).toContain('Importando a la base de datos... 85%');
    http.expectOne('/api/enfoque/insertar').flush({ d: 1, r: 'Importación completa' });
    fixture.detectChanges();
    expect(status.textContent).toContain('¡Completado! 100%');
    expect(bar().style.width).toBe('100%');
    expect(status.getAttribute('aria-valuenow')).toBe('100');
    expect(bar().classList).not.toContain('upload-panel__progress-fill--error');

    // Reintento con error: la barra se conserva en el último hito y se marca en rojo.
    button.click();
    http.expectOne('/api/files/upload').flush({ d: true });
    http.expectOne('/api/files/checkexists').flush({ d: '<table><tr><td>Delimitador incorrecto</td></tr></table>' });
    fixture.detectChanges();
    expect(status.textContent).toContain('Verificando archivo... 25%');
    expect(bar().classList).toContain('upload-panel__progress-fill--error');

    // Elegir un archivo nuevo oculta la barra (estado "newfile" del legado).
    input.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    expect(root.querySelector('[role="progressbar"]')).toBeNull();
    expect(root.querySelector('.import-status__panel')).toBeNull();
    http.verify();
  });

  it('envía los filtros seleccionados y muestra el resultado parcial', () => {
    const fixture = createEnfoque();
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    const panel: PanelCarga = fixture.debugElement.query(By.directive(PanelCarga)).componentInstance;
    panel.formulario.controls.sociedad.setValue('SOC1');
    const divisionsRequest = http.expectOne((request) =>
      request.url === '/shared/personneldivisions',
    );
    expect(divisionsRequest.request.params.get('society')).toBe('SOC1');
    divisionsRequest.flush([]);
    panel.formulario.controls.division.setValue('DIV1');
    fixture.componentInstance.subirArchivo(new File(['datos'], 'enfoque.csv'));
    http.expectOne('/api/files/upload').flush({ d: true });
    http.expectOne('/api/files/checkexists').flush({ d: true });
    http.expectOne('/api/files/validate').flush({ d: true });
    http.expectOne('/api/enfoque/csrf').flush({ token: 'token-prueba' });
    const importacion = http.expectOne('/api/enfoque/insertar');
    expect(importacion.request.body.Society).toBe('SOC1');
    expect(importacion.request.body.PersonnelDivision).toBe('DIV1');
    importacion.flush({ d: 2, r: 'Carga parcial', f: 'resultado.xlsx' });
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('.import-status__panel--warning')?.textContent).toContain('Carga parcial');
    expect(fixture.nativeElement.textContent).toContain('Descargar registros inválidos');
    http.verify();
  });

  it('muestra la tabla de problemas con sus controles cuando falla la importación', async () => {
    const fixture = createEnfoque();
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    fixture.componentInstance.subirArchivo(new File(['datos'], 'enfoque.csv'));
    http.expectOne('/api/files/upload').flush({ d: true });
    http.expectOne('/api/files/checkexists').flush({ d: true });
    http.expectOne('/api/files/validate').flush({ d: true });
    http.expectOne('/api/enfoque/csrf').flush({ token: 'token-prueba' });
    http.expectOne('/api/enfoque/insertar').flush({ error: 'Error' }, { status: 500, statusText: 'Error' });
    fixture.detectChanges();
    const root: HTMLElement = fixture.nativeElement;
    const panel = root.querySelector('component-panel-carga + section')!;
    expect(panel.querySelector('h2')?.textContent).toBe('Detalle de problemas');
    expect(Array.from(panel.querySelectorAll('th'), th => th.textContent)).toEqual(['Problema', 'Detalles']);
    expect(panel.querySelector('tbody td[role="alert"]')?.textContent).toContain('Verifica los datos antes de reintentar');
    expect(panel.textContent).not.toContain('Cantidad de registros');
    expect(root.querySelector('component-panel-carga [role="alert"]')).toBeNull();
    expect(fixture.nativeElement.textContent).not.toContain('¡Completado!');
    await vi.dynamicImportSettled();
    await vi.waitFor(() => {
      expect(panel.querySelector('.buttons-copy')?.textContent).toContain('Copiar');
      expect(panel.querySelector('.buttons-excel')?.textContent).toContain('Exportar');
      expect(panel.querySelector('input[type="search"]')).not.toBeNull();
      expect(panel.querySelector('.dt-info')?.textContent).toContain('1 de 1 registros');
    }, { timeout: 5000 });
    http.verify();
  });

  it('presenta dos filas y el archivo de detalle cuando el backend confirma registros inválidos', async () => {
    const fixture = createEnfoque();
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    fixture.componentInstance.subirArchivo(new File(['datos'], 'enfoque.csv'));
    http.expectOne('/api/files/upload').flush({ d: true });
    http.expectOne('/api/files/checkexists').flush({ d: true });
    http.expectOne('/api/files/validate').flush({ d: true });
    http.expectOne('/api/enfoque/csrf').flush({ token: 'token-prueba' });
    http.expectOne('/api/enfoque/insertar').flush({
      d: 0, f: 'resultado.xlsx', r: 'Sin importación',
      registros: { enviados: 7, insertados: 0, invalidos: 7 },
    });
    fixture.detectChanges();
    const panel = (fixture.nativeElement as HTMLElement).querySelector('.detalle-problemas')!;
    expect(panel.querySelector('button[aria-label="Descargar registros inválidos"]')).not.toBeNull();
    await vi.dynamicImportSettled();
    await vi.waitFor(() => expect(panel.querySelector('.dt-info')?.textContent).toContain('2 de 2 registros'));
    const filas = panel.querySelectorAll<HTMLTableRowElement>('tbody tr');
    expect(filas).toHaveLength(2);
    expect(filas[0].cells[1].textContent).toBe('Enviados: 7, Insertados: 0, Inválidos: 7.');
    expect(filas[1].textContent).toContain('No se encontró información válida');
    http.verify();
  });

  it('muestra el detalle de errores del archivo y permite intentar de nuevo', () => {
    const fixture = createEnfoque();
    fixture.detectChanges();
    const root: HTMLElement = fixture.nativeElement;
    const input = root.querySelector<HTMLInputElement>('input[type="file"]')!;
    const button = root.querySelector<HTMLButtonElement>('.import-button')!;
    const http = TestBed.inject(HttpTestingController);
    Object.defineProperty(input, 'files', {
      configurable: true, value: { item: () => new File(['datos'], 'enfoque.xlsx') },
    });
    input.dispatchEvent(new Event('change'));
    button.click();
    http.expectOne('/api/files/upload').flush({ d: true });
    http.expectOne('/api/files/checkexists').flush({ d: true });
    http.expectOne('/api/files/validate').flush({
      d: '<table><tr><td>Formato incorrecto en Fila #2</td><td>Fecha inválida</td></tr></table>',
    });
    fixture.detectChanges();
    const tabla = root.querySelector('.detalle-problemas [role="alert"] table');
    expect(tabla?.textContent).toContain('Fecha inválida');
    expect(tabla?.textContent).toContain('Fila #2');
    expect(root.textContent).not.toContain('validado correctamente');
    expect(button.disabled).toBe(false);
    input.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    expect(root.querySelector('[role="alert"]')).toBeNull();
    http.verify();
  });

  it('detiene la validación si falla la comprobación del archivo', () => {
    const fixture = createEnfoque();
    fixture.detectChanges();
    const root: HTMLElement = fixture.nativeElement;
    const input = root.querySelector<HTMLInputElement>('input[type="file"]')!;
    const button = root.querySelector<HTMLButtonElement>('.import-button')!;
    const http = TestBed.inject(HttpTestingController);
    Object.defineProperty(input, 'files', {
      configurable: true, value: { item: () => new File(['datos'], 'enfoque.csv') },
    });
    input.dispatchEvent(new Event('change'));
    button.click();
    http.expectOne('/api/files/upload').flush({ d: true });
    http.expectOne('/api/files/checkexists').flush({ d: '<table><tr><td>Delimitador incorrecto</td></tr></table>' });
    fixture.detectChanges();
    expect(root.querySelector('.detalle-problemas [role="alert"] table')?.textContent).toContain('Delimitador incorrecto');
    http.expectNone('/api/files/validate');
    http.verify();
  });

  it('muestra errores del servidor y no intenta subir archivos inválidos', () => {
    const fixture = createEnfoque();
    fixture.detectChanges();
    const root: HTMLElement = fixture.nativeElement;
    const input = root.querySelector<HTMLInputElement>('input[type="file"]')!;
    const button = root.querySelector<HTMLButtonElement>('.import-button')!;
    const http = TestBed.inject(HttpTestingController);
    Object.defineProperty(input, 'files', {
      configurable: true, value: { item: () => new File(['datos'], 'enfoque.txt') },
    });
    input.dispatchEvent(new Event('change'));
    button.click();
    fixture.detectChanges();
    expect(root.textContent).toContain('Solo se permiten archivos CSV o XLSX.');
    http.expectNone('/api/files/upload');

    Object.defineProperty(input, 'files', {
      configurable: true, value: { item: () => new File(['datos'], 'enfoque.csv') },
    });
    input.dispatchEvent(new Event('change'));
    button.click();
    http.expectOne('/api/files/upload').flush({ d: false, m: 'No se pudo guardar el archivo.' });
    fixture.detectChanges();
    expect(root.querySelector('[role="alert"]')?.textContent).toContain('No se pudo guardar el archivo.');

    button.click();
    http.expectOne('/api/files/upload').flush(null, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();
    expect(root.querySelector('[role="alert"]')?.textContent).toContain('Verifica que el backend esté disponible.');
    http.verify();
  });

  it('acepta hasta 100 MB y rechaza archivos mayores', () => {
    const fixture = createEnfoque();
    fixture.detectChanges();
    const root: HTMLElement = fixture.nativeElement;
    const input = root.querySelector<HTMLInputElement>('input[type="file"]')!;
    const button = root.querySelector<HTMLButtonElement>('.import-button')!;
    const file = new File(['datos'], 'enfoque.csv');
    Object.defineProperty(input, 'files', { configurable: true, value: { item: () => file } });

    Object.defineProperty(file, 'size', { configurable: true, value: 100 * 1024 * 1024 });
    input.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    expect(root.textContent).toContain('Tamaño máximo: 100 MB');
    expect(root.textContent).toContain('Archivo válido.');

    Object.defineProperty(file, 'size', { configurable: true, value: 100 * 1024 * 1024 + 1 });
    input.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    expect(root.textContent).toContain('El archivo supera el límite de 100 MB.');
    button.click();
    TestBed.inject(HttpTestingController).expectNone('/api/files/upload');
  });
});

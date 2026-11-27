import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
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

  it('sube y valida un archivo antes de mostrar éxito', () => {
    const fixture = TestBed.createComponent(Enfoque);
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
    expect(button.disabled).toBe(false);
    expect(root.textContent).toContain('Archivo subido y validado correctamente');
    expect(root.textContent).toContain('importación a la base de datos aún está pendiente');
    http.verify();
  });

  it('muestra la barra de progreso con los hitos de la carga y la marca en error al fallar', () => {
    const fixture = TestBed.createComponent(Enfoque);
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
    expect(root.querySelector('.progress')).toBeNull();

    button.click();
    fixture.detectChanges();
    const bar = () => root.querySelector<HTMLElement>('.progress__bar')!;
    expect(bar().textContent).toContain('Subiendo archivo... 10%');
    expect(bar().style.width).toBe('10%');
    expect(bar().classList).toContain('progress__bar--animada');

    http.expectOne('/api/files/upload').flush({ d: true });
    fixture.detectChanges();
    expect(bar().textContent).toContain('Verificando archivo... 25%');

    http.expectOne('/api/files/checkexists').flush({ d: true });
    fixture.detectChanges();
    expect(bar().textContent).toContain('Validando formato de Excel 50%');

    http.expectOne('/api/files/validate').flush({ d: true });
    fixture.detectChanges();
    expect(bar().textContent).toContain('¡Completado! 100%');
    expect(bar().style.width).toBe('100%');
    expect(bar().classList).not.toContain('progress__bar--animada');
    expect(bar().classList).not.toContain('progress__bar--error');

    // Reintento con error: la barra se conserva en el último hito y se marca en rojo.
    button.click();
    http.expectOne('/api/files/upload').flush({ d: true });
    http.expectOne('/api/files/checkexists').flush({ d: '<table><tr><td>Delimitador incorrecto</td></tr></table>' });
    fixture.detectChanges();
    expect(bar().textContent).toContain('Verificando archivo... 25%');
    expect(bar().classList).toContain('progress__bar--error');
    expect(bar().classList).not.toContain('progress__bar--animada');

    // Elegir un archivo nuevo oculta la barra (estado "newfile" del legado).
    input.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    expect(root.querySelector('.progress')).toBeNull();
    http.verify();
  });

  it('muestra el detalle de errores del archivo y permite intentar de nuevo', () => {
    const fixture = TestBed.createComponent(Enfoque);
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
    expect(root.querySelector('[role="alert"]')?.textContent).toContain('Fecha inválida');
    expect(root.querySelector('[role="alert"]')?.textContent).toContain('Fila #2');
    expect(root.textContent).not.toContain('validado correctamente');
    expect(button.disabled).toBe(false);
    input.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    expect(root.querySelector('[role="alert"]')).toBeNull();
    http.verify();
  });

  it('detiene la validación si falla la comprobación del archivo', () => {
    const fixture = TestBed.createComponent(Enfoque);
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
    expect(root.querySelector('[role="alert"]')?.textContent).toContain('Delimitador incorrecto');
    http.expectNone('/api/files/validate');
    http.verify();
  });

  it('muestra errores del servidor y no intenta subir archivos inválidos', () => {
    const fixture = TestBed.createComponent(Enfoque);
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
    const fixture = TestBed.createComponent(Enfoque);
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

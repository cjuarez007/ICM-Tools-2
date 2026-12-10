import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { MainModule } from '../../main-module';
import { PanelCarga } from './panel-carga';

describe('PanelCarga: sociedades', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [MainModule],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
  });

  afterEach(() => TestBed.inject(HttpTestingController).verify());

  it('carga las sociedades y mantiene la selección inicial vacía', () => {
    const fixture = TestBed.createComponent(PanelCarga);
    fixture.detectChanges();
    const select: HTMLSelectElement = fixture.nativeElement.querySelector('#sociedad');
    expect(select.disabled).toBe(true);
    expect(select.textContent).toContain('Cargando...');
    TestBed.inject(HttpTestingController).expectOne('/api/shared/societies')
      .flush([{ IDSociety: '10', Description: '(10) Sociedad' }]);
    fixture.detectChanges();
    expect(select.disabled).toBe(false);
    expect(select.options.length).toBe(2);
    expect(select.options[1].textContent).toBe('(10) Sociedad');
    expect(fixture.componentInstance.formulario.controls.sociedad.value).toBeNull();
    select.selectedIndex = 1;
    select.dispatchEvent(new Event('change'));
    expect(fixture.componentInstance.formulario.controls.sociedad.value).toBe('10');
  });

  it('muestra errores al cargar sociedades', () => {
    const fixture = TestBed.createComponent(PanelCarga);
    const log = vi.spyOn(console, 'error').mockImplementation(() => {});
    fixture.detectChanges();
    TestBed.inject(HttpTestingController).expectOne('/api/shared/societies')
      .flush({}, { status: 500, statusText: 'Error' });
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('#sociedad').disabled).toBe(true);
    expect(fixture.nativeElement.querySelector('[role=alert]').textContent)
      .toContain('No se pudieron cargar las sociedades');
    log.mockRestore();
  });

  it('no solicita sociedades en modo soloTodas ni con opciones externas vacías', () => {
    const todas = TestBed.createComponent(PanelCarga);
    todas.componentRef.setInput('soloTodas', true);
    todas.detectChanges();
    expect(todas.componentInstance.formulario.controls.sociedad.value).toBe(-1);
    const externas = TestBed.createComponent(PanelCarga);
    externas.componentRef.setInput('sociedades', []);
    externas.detectChanges();
    TestBed.inject(HttpTestingController).expectNone('/api/shared/societies');
  });

  it('espera acceso antes de mostrar el panel o consultar sociedades', () => {
    const fixture = TestBed.createComponent(PanelCarga);
    const http = TestBed.inject(HttpTestingController);
    fixture.componentRef.setInput('accesoPermitido', false);
    fixture.componentRef.setInput('mensajeAcceso', 'Acceso no disponible');
    fixture.componentRef.setInput('mostrarProgreso', true);
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('.upload-panel')).toBeNull();
    expect(fixture.nativeElement.textContent).toContain('Acceso no disponible');
    http.expectNone('/api/shared/societies');

    fixture.componentRef.setInput('mensajeAcceso', '');
    fixture.componentRef.setInput('accesoPermitido', true);
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('.upload-panel')).not.toBeNull();
    expect(fixture.nativeElement.querySelector('app-loading-bar')).not.toBeNull();
    http.expectOne('/api/shared/societies').flush([]);

    fixture.componentRef.setInput('accesoPermitido', false);
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('.upload-panel')).toBeNull();
  });

  it('muestra los resultados y mensajes recibidos sin depender de una pantalla específica', () => {
    const fixture = TestBed.createComponent(PanelCarga);
    fixture.componentRef.setInput('soloTodas', true);
    fixture.componentRef.setInput('nombreCarga', 'Otro módulo');
    fixture.componentRef.setInput('mensajeResultado', '<p>Resultado recibido</p>');
    fixture.componentRef.setInput('mensajeError', '<p>Error recibido</p>');
    fixture.componentRef.setInput('detalleError', 'Detalle recibido');
    fixture.componentRef.setInput('mensajeCarga', 'Mensaje de carga');
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Mensaje de carga');
    expect(fixture.nativeElement.querySelector('.resultado-carga')).toBeNull();

    fixture.componentRef.setInput('estadoResultado', 'success');
    fixture.detectChanges();
    const success = fixture.nativeElement.querySelector('[aria-label="Resultado de importación"]');
    expect(success.textContent).toContain('Confirmación de Carga Exitosa de Otro módulo');
    expect(success.textContent).toContain('Resultado recibido');

    fixture.componentRef.setInput('estadoResultado', 'partial');
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[aria-label="Resultado parcial de importación"]').textContent)
      .toContain('carga parcial de Otro módulo');

    fixture.componentRef.setInput('estadoResultado', 'error');
    fixture.detectChanges();
    const error = fixture.nativeElement.querySelector('[aria-label="Errores de importación"]');
    expect(error.textContent).toContain('Error recibido');
    expect(error.textContent).toContain('Detalle recibido');
  });

  it('habilita la importación solo con un archivo válido y vuelve a deshabilitarla al limpiar', () => {
    const fixture = TestBed.createComponent(PanelCarga);
    fixture.componentRef.setInput('soloTodas', true);
    fixture.detectChanges();
    const button: HTMLButtonElement = fixture.nativeElement.querySelector('button.import-button');
    const input: HTMLInputElement = fixture.nativeElement.querySelector('input[type=file]');
    expect(button.disabled).toBe(true);
    expect(button.querySelector('path')?.getAttribute('d')).toBe('M12 16V4m0 0 5 5m-5-5-5 5M5 20h14');

    const selectFile = (file: File | null) => {
      Object.defineProperty(input, 'files', {
        value: { item: () => file }, configurable: true,
      });
      input.dispatchEvent(new Event('change'));
      fixture.detectChanges();
    };

    selectFile(new File(['contenido'], 'invalido.txt'));
    expect(button.disabled).toBe(true);
    expect(fixture.nativeElement.textContent).toContain('Solo se permiten archivos CSV o XLSX.');
    expect(button.querySelector('path')?.getAttribute('d')).toBe('M12 16V4m0 0 5 5m-5-5-5 5M5 20h14');
    selectFile(new File([], 'vacio.csv'));
    expect(button.disabled).toBe(true);
    selectFile(new File(['contenido'], 'tiendas.csv'));
    expect(button.disabled).toBe(false);
    expect(fixture.nativeElement.textContent).not.toContain('Archivo válido.');
    expect(fixture.nativeElement.querySelector('.file-validation')).toBeNull();
    expect(button.querySelector('path')?.getAttribute('d')).toBe('M8 5v14l11-7z');
    selectFile(null);
    expect(button.disabled).toBe(true);
    expect(button.querySelector('path')?.getAttribute('d')).toBe('M12 16V4m0 0 5 5m-5-5-5 5M5 20h14');
  });

  it.each([false, true])('avisa sin importar si faltan filtros (tercer filtro visible: %s)', (mostrarTercerFiltro) => {
    const fixture = TestBed.createComponent(PanelCarga);
    fixture.componentRef.setInput('sociedades', [{ value: 1, label: 'Sociedad A' }]);
    fixture.componentRef.setInput('divisiones', [{ value: 2, label: 'División B' }]);
    fixture.componentRef.setInput('mostrarTercerFiltro', mostrarTercerFiltro);
    fixture.componentRef.setInput('tercerFiltroOpciones', [{ value: 'periodo', label: 'Periodo' }]);
    fixture.detectChanges();
    const button: HTMLButtonElement = fixture.nativeElement.querySelector('button.import-button');
    const input: HTMLInputElement = fixture.nativeElement.querySelector('input[type=file]');
    const component = fixture.componentInstance;
    const importar = vi.spyOn(component.importar, 'emit');
    const archivo = new File(['contenido'], 'tiendas.csv');

    Object.defineProperty(input, 'files', {
      value: { item: () => archivo }, configurable: true,
    });
    input.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    expect(button.disabled).toBe(false);
    expect(fixture.nativeElement.querySelector('.aviso-carga')).toBeNull();
    button.click();
    fixture.detectChanges();
    expect(importar).not.toHaveBeenCalled();
    expect(fixture.nativeElement.querySelector('.aviso-carga[role=alert]').textContent)
      .toContain('Seleccione filtros y archivo para la carga.');

    component.formulario.controls.sociedad.setValue(1);
    button.click();
    fixture.detectChanges();
    expect(importar).not.toHaveBeenCalled();
    expect(fixture.nativeElement.querySelector('.aviso-carga')).not.toBeNull();

    component.formulario.controls.division.setValue(2);
    if (mostrarTercerFiltro) {
      button.click();
      fixture.detectChanges();
      expect(importar).not.toHaveBeenCalled();
      expect(fixture.nativeElement.querySelector('.aviso-carga')).not.toBeNull();
      component.formulario.controls.tercerFiltro.setValue('periodo');
    }
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('.aviso-carga')).toBeNull();
    expect(button.disabled).toBe(false);
    button.click();
    fixture.detectChanges();
    expect(importar).toHaveBeenCalledExactlyOnceWith(archivo);
    expect(fixture.nativeElement.querySelector('.aviso-carga')).toBeNull();
  });

  it('advierte y no importa al invocar la carga sin archivo aunque los filtros estén completos', () => {
    const fixture = TestBed.createComponent(PanelCarga);
    fixture.componentRef.setInput('soloTodas', true);
    fixture.detectChanges();
    const importar = vi.spyOn(fixture.componentInstance.importar, 'emit');

    fixture.componentInstance.iniciarImportacion();
    fixture.detectChanges();

    expect(importar).not.toHaveBeenCalled();
    expect(fixture.nativeElement.querySelector('.aviso-carga[role=alert]').textContent)
      .toContain('Seleccione filtros y archivo para la carga.');
  });

  it('cancela la solicitud al recibir opciones externas o destruirse', () => {
    const fixture = TestBed.createComponent(PanelCarga);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    const pending = http.expectOne('/api/shared/societies');
    fixture.componentRef.setInput('sociedades', [{ value: 'x', label: 'Externa' }]);
    fixture.detectChanges();
    expect(pending.cancelled).toBe(true);
    expect(fixture.nativeElement.querySelector('#sociedad').textContent).toContain('Externa');
    fixture.componentRef.setInput('sociedades', undefined);
    fixture.detectChanges();
    const pendingOnDestroy = http.expectOne('/api/shared/societies');
    fixture.destroy();
    expect(pendingOnDestroy.cancelled).toBe(true);
  });

  it('mantiene deshabilitada la sociedad al completar la carga durante una importación', () => {
    const fixture = TestBed.createComponent(PanelCarga);
    fixture.detectChanges();
    fixture.componentInstance.setFormStatus('processing');
    TestBed.inject(HttpTestingController).expectOne('/api/shared/societies').flush([]);
    fixture.detectChanges();
    expect(fixture.componentInstance.formulario.controls.sociedad.disabled).toBe(true);
    fixture.componentInstance.setFormStatus('success');
    expect(fixture.componentInstance.formulario.controls.sociedad.enabled).toBe(true);
  });

  it('cancela la carga al activar soloTodas y vuelve a cargar al desactivarlo', () => {
    const fixture = TestBed.createComponent(PanelCarga);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    const pending = http.expectOne('/api/shared/societies');
    fixture.componentRef.setInput('soloTodas', true);
    fixture.detectChanges();
    expect(pending.cancelled).toBe(true);
    expect(fixture.componentInstance.formulario.controls.sociedad.value).toBe(-1);
    expect(fixture.nativeElement.querySelector('#sociedad').textContent).toContain('(!)TODAS');
    fixture.componentRef.setInput('soloTodas', false);
    fixture.detectChanges();
    http.expectOne('/api/shared/societies').flush([]);
    fixture.detectChanges();
    expect(fixture.componentInstance.formulario.controls.sociedad.value).toBeNull();
    expect(fixture.nativeElement.querySelector('#sociedad').disabled).toBe(false);
  });
});

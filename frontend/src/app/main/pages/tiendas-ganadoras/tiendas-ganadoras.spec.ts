import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router } from '@angular/router';
import { By } from '@angular/platform-browser';
import { MainModule } from '../../main-module';
import { PanelCarga } from '../../components/panel-carga/panel-carga';
import { TiendasGanadoras } from './tiendas-ganadoras';
import { LoadingBar } from '../../../shared/loading-bar/loading-bar';
import { InsertDataErrorService } from '../../../shared/insert-data-error/insert-data-error.service';
import { SharedService } from '../../../shared/shared.service';
import { ConfigService } from '../../../shared/config/config.service';
import { FileDownloadService } from '../../../shared/file-download/file-download.service';
import Swal from 'sweetalert2';

describe('TiendasGanadoras', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [MainModule],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    const loading = TestBed.inject(ConfigService).load();
    TestBed.inject(HttpTestingController).expectOne('config/config.json').flush({
      apiUrlDev: 'http://localhost:4200/',
    });
    await loading;
  });

  afterEach(() => {
    TestBed.inject(HttpTestingController).verify();
  });

  it('uses the page configuration and enforces the 100 MB file limit', () => {
    const fixture = TestBed.createComponent(TiendasGanadoras);
    fixture.detectChanges();
    TestBed.inject(HttpTestingController).expectOne('http://localhost:4200/api/tiendasganadoras/access')
      .flush({ loginPage: '/login' });
    fixture.detectChanges();
    expect(fixture.componentInstance.pageConfig).toEqual({
      FileType: 'TiendasGanadoras',
      maxFileSize: 100 * 1024 * 1024,
      columns: ['PLAZA', 'TIENDA', 'CONCURSO'],
      types: ['String', 'String', 'String'],
      LogPage: 'Tiendas Ganadoras',
      LogType: 'Validacion',
      LogBody: 'Inicia validación para carga de Tiendas Ganadoras',
    });
    const panel = fixture.debugElement.query(By.directive(PanelCarga)).componentInstance as PanelCarga;
    expect(panel.limiteMb).toBe(100);
    const file = new File(['x'], 'tiendas.xlsx');
    Object.defineProperty(file, 'size', { value: 100 * 1024 * 1024, configurable: true });
    panel.formulario.controls.archivo.setValue(file);
    expect(panel.validarArchivo()).toBe(true);
    Object.defineProperty(file, 'size', { value: 100 * 1024 * 1024 + 1 });
    expect(panel.validarArchivo()).toBe(false);
    expect(panel.mensajeArchivo).toContain('100 MB');
  });

  async function startImport() {
    const fixture = TestBed.createComponent(TiendasGanadoras);
    const http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
    http.expectOne('http://localhost:4200/api/tiendasganadoras/access').flush({ loginPage: '/login' });
    fixture.detectChanges();
    const file = new File(['PLAZA,TIENDA,CONCURSO\n10CAN,50GLC,4'], 'tiendas.CSV');
    const input: HTMLInputElement = fixture.nativeElement.querySelector('input[type=file]');
    Object.defineProperty(input, 'files', { value: { item: () => file }, configurable: true });
    input.dispatchEvent(new Event('change'));
    http.expectOne('http://localhost:4200/api/tiendasganadoras/uploadfile').flush({ d: true, r: 'Cargado' });
    fixture.detectChanges();
    fixture.nativeElement.querySelector('button.import-button').click();
    fixture.detectChanges();
    return { fixture, http };
  }

  it('checks, validates, inserts and deletes the uploaded file on success', async () => {
    const { fixture, http } = await startImport();
    const check = http.expectOne('/api/files/checkexists');
    expect(check.request.body).toEqual({ FileType: 'TiendasGanadoras', Extension: '.csv' });
    check.flush({ d: true });
    const validation = http.expectOne('/api/files/validate');
    expect(validation.request.body.columns).toEqual(['PLAZA', 'TIENDA', 'CONCURSO']);
    expect(validation.request.body.types).toEqual(['String', 'String', 'String']);
    expect(validation.request.body.nulleable_columns).toBeUndefined();
    expect(validation.request.body.LogPage).toBe('Tiendas Ganadoras');
    expect(validation.request.body.LogType).toBe('Validacion');
    expect(validation.request.body.LogBody).toBe('Inicia validación para carga de Tiendas Ganadoras');
    validation.flush({ d: true });
    await Promise.resolve();
    const insert = http.expectOne('http://localhost:4200/api/tiendasganadoras/insertdata');
    expect(insert.request.body).toEqual({ FileType: 'TiendasGanadoras', Extension: '.csv' });
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Insertando datos');
    insert.flush({ d: 1, r: '<table><thead><tr><th>Estatus</th></tr></thead><tbody><tr><td>Correcto</td></tr></tbody></table>' });
    await vi.waitFor(() => expect(fixture.componentInstance.formStatus.status()).toBe('success'));
    const cleanup = http.expectOne('/api/files/deleteuploaded');
    expect(cleanup.request.body).toEqual({ FileType: 'TiendasGanadoras', Extension: '.csv' });
    cleanup.flush({ d: true });
    await vi.waitFor(() => expect(fixture.componentInstance.importando).toBe(false));
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[aria-label="Resultado de importación"]').textContent).toContain('Correcto');
    const result = fixture.nativeElement.querySelector('[aria-label="Resultado de importación"]');
    expect(result.querySelector('h2').textContent).toContain('Confirmación de Carga Exitosa de Tiendas Ganadoras');
    expect(result.querySelector('.resultado-carga__badge').textContent).toContain('Listo');
    expect(result.querySelector('.dt-container')).not.toBeNull();
    expect(result.querySelector('.buttons-copy')).not.toBeNull();
    expect(result.querySelector('.buttons-excel')).not.toBeNull();
    expect(result.querySelector('.dt-search input')).not.toBeNull();
    const controls = result.querySelector('.resultado-carga__controles');
    expect(controls.children[0].classList.contains('dt-buttons')).toBe(true);
    expect(controls.children[1].classList.contains('dt-search')).toBe(true);
    const footer = result.querySelector('.resultado-carga__pie');
    expect(footer.children[0].classList.contains('dt-info')).toBe(true);
    expect(footer.children[0].textContent).toContain('Mostrando de 1 a 1 de 1 registros');
    expect(footer.children[1].classList.contains('dt-paging')).toBe(true);
    expect(footer.children[1].textContent).toContain('Anterior');
    expect(footer.children[1].textContent).toContain('Siguiente');
  });

  it('stops after invalid validation and displays its table', async () => {
    const { fixture, http } = await startImport();
    http.expectOne('/api/files/checkexists').flush({ d: true });
    http.expectOne('/api/files/validate').flush({ d: '<table><tr><td>Error</td><td>Formato inválido</td></tr></table>' });
    await vi.waitFor(() => expect(fixture.componentInstance.importando).toBe(false));
    fixture.detectChanges();
    const result = fixture.nativeElement.querySelector('[aria-label="Errores de importación"]');
    expect(result.textContent).toContain('Formato inválido');
    expect(result.querySelector('h2').textContent).toBe('Detalle de problemas');
    expect(result.querySelector('.resultado-carga__badge').textContent).toContain('Problema');
    const controls = result.querySelector('.resultado-carga__controles');
    expect(controls.children[0].classList.contains('dt-buttons')).toBe(true);
    expect(controls.children[1].classList.contains('dt-search')).toBe(true);
    expect(controls.querySelector('.buttons-copy')).not.toBeNull();
    expect(controls.querySelector('.buttons-excel')).not.toBeNull();
    const footer = result.querySelector('.resultado-carga__pie');
    expect(footer.children[0].classList.contains('dt-info')).toBe(true);
    expect(footer.children[0].textContent).toContain('Mostrando de 1 a 1 de 1 registros');
    expect(footer.children[1].classList.contains('dt-paging')).toBe(true);
    expect(footer.children[1].textContent).toContain('Anterior');
    expect(footer.children[1].textContent).toContain('Siguiente');
    http.expectNone('http://localhost:4200/api/tiendasganadoras/insertdata');
    http.expectNone('/api/files/deleteuploaded');
  });

  it('does not validate or insert when the uploaded file is missing', async () => {
    const { fixture, http } = await startImport();
    http.expectOne('/api/files/checkexists').flush({ d: false, m: 'Archivo inexistente' });
    await vi.waitFor(() => expect(fixture.componentInstance.importando).toBe(false));
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Archivo inexistente');
    http.expectNone('/api/files/validate');
    http.expectNone('http://localhost:4200/api/tiendasganadoras/insertdata');
  });

  it('reports a cleanup failure after a successful insert', async () => {
    const { fixture, http } = await startImport();
    http.expectOne('/api/files/checkexists').flush({ d: true });
    http.expectOne('/api/files/validate').flush({ d: true });
    await Promise.resolve();
    http.expectOne('http://localhost:4200/api/tiendasganadoras/insertdata').flush({ d: 1, r: 'Correcto' });
    await Promise.resolve();
    http.expectOne('/api/files/deleteuploaded').flush({ d: false });
    await vi.waitFor(() => expect(fixture.componentInstance.importando).toBe(false));
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Error al eliminar el Excel del servidor');
  });

  it('does not start an import when the initial upload was rejected', () => {
    const fixture = TestBed.createComponent(TiendasGanadoras);
    const http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
    http.expectOne('http://localhost:4200/api/tiendasganadoras/access').flush({ loginPage: '/login' });
    fixture.detectChanges();
    const input: HTMLInputElement = fixture.nativeElement.querySelector('input[type=file]');
    const file = new File(['datos'], 'tiendas.csv');
    Object.defineProperty(input, 'files', { value: { item: () => file }, configurable: true });
    input.dispatchEvent(new Event('change'));
    http.expectOne('http://localhost:4200/api/tiendasganadoras/uploadfile').flush({ d: false, r: 'Rechazado' });
    fixture.detectChanges();
    fixture.nativeElement.querySelector('button.import-button').click();
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Debe cargar correctamente el archivo');
    http.expectNone('/api/files/checkexists');
  });

  it('reports an insert failure and still deletes the uploaded file', async () => {
    const { fixture, http } = await startImport();
    http.expectOne('/api/files/checkexists').flush({ d: true });
    http.expectOne('/api/files/validate').flush({ d: true });
    await Promise.resolve();
    http.expectOne('http://localhost:4200/api/tiendasganadoras/insertdata').flush({}, { status: 500, statusText: 'Error' });
    await vi.waitFor(() => expect(fixture.componentInstance.formStatus.errorMessage()).toBe('Error de comunicación (insert).'));
    http.expectOne('/api/files/deleteuploaded').flush({ d: true });
    await vi.waitFor(() => expect(fixture.componentInstance.importando).toBe(false));
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Error de comunicación (insert).');
  });

  it('confirms partial import after downloading its report', async () => {
    const { fixture, http } = await startImport();
    const download = vi.spyOn(fixture.debugElement.injector.get(FileDownloadService), 'downloadAndDeleteFile')
      .mockResolvedValue(undefined);
    const alert = vi.spyOn(Swal, 'fire').mockResolvedValue({ isConfirmed: true, isDenied: false, isDismissed: false });
    try {
      http.expectOne('/api/files/checkexists').flush({ d: true });
      http.expectOne('/api/files/validate').flush({ d: true });
      await Promise.resolve();
      http.expectOne('http://localhost:4200/api/tiendasganadoras/insertdata').flush({ d: 5, r: 'Incompleto', f: 'reporte.xlsx' });
      await Promise.resolve();
      http.expectOne('/api/files/deleteuploaded').flush({ d: true });
      await vi.waitFor(() => expect(alert).toHaveBeenCalledOnce());
      await vi.waitFor(() => expect(fixture.componentInstance.formStatus.status()).toBe('processing'));
      http.expectOne('http://localhost:4200/api/tiendasganadoras/uploaddata').flush({
        d: 2,
        r: '<table><thead><tr><th>Estatus</th><th>Mensaje</th></tr></thead><tbody><tr><td>Ejecución Parcial Completada</td><td>Se ejecutó parcialmente el proceso.</td></tr></tbody></table>',
      });
      await vi.waitFor(() => expect(fixture.componentInstance.importando).toBe(false));
      fixture.detectChanges();
      expect(download).toHaveBeenCalledOnce();
      const result = fixture.nativeElement.querySelector('[aria-label="Resultado parcial de importación"]');
      expect(result.querySelector('h2').textContent).toBe('Confirmación de carga parcial de Tiendas Ganadoras');
      expect(result.querySelector('.resultado-carga__badge').textContent).toContain('Advertencia');
      expect(result.textContent).toContain('Ejecución Parcial Completada');
      expect(result.textContent).toContain('Se ejecutó parcialmente el proceso.');
      expect(result.querySelector('.resultado-carga__controles .buttons-copy')).not.toBeNull();
      expect(result.querySelector('.resultado-carga__controles .dt-search')).not.toBeNull();
      expect(result.querySelector('.resultado-carga__pie .dt-paging')).not.toBeNull();
    } finally {
      download.mockRestore();
      alert.mockRestore();
    }
  });

  it('uploads a valid selected file without showing loading or success messages', () => {
    const fixture = TestBed.createComponent(TiendasGanadoras);
    fixture.detectChanges();
    TestBed.inject(HttpTestingController).expectOne('http://localhost:4200/api/tiendasganadoras/access')
      .flush({ loginPage: '/login' });
    fixture.detectChanges();
    const panel: PanelCarga = fixture.debugElement.query(By.directive(PanelCarga)).componentInstance;
    const file = new File(['data'], 'tiendas.csv');
    const input = fixture.nativeElement.querySelector('input[type=file]');
    Object.defineProperty(input, 'files', { value: { item: () => file } });
    panel.onArchivoSeleccionado({ target: input } as Event);
    fixture.detectChanges();
    expect(input.disabled).toBe(true);
    expect(fixture.nativeElement.textContent).not.toContain('Cargando archivo...');

    const request = TestBed.inject(HttpTestingController).expectOne('http://localhost:4200/api/tiendasganadoras/uploadfile');
    expect(request.request.method).toBe('POST');
    expect(request.request.body.get('file')).toBe(file);
    request.flush({ d: true, r: 'Archivo cargado correctamente' });
    fixture.detectChanges();
    expect(input.disabled).toBe(false);
    expect(fixture.nativeElement.textContent).not.toContain('Archivo cargado correctamente');
  });

  it('shows an error when the upload fails', () => {
    const fixture = TestBed.createComponent(TiendasGanadoras);
    fixture.detectChanges();
    TestBed.inject(HttpTestingController).expectOne('http://localhost:4200/api/tiendasganadoras/access')
      .flush({ loginPage: '/login' });
    fixture.componentInstance.subirArchivo(new File(['data'], 'tiendas.csv'));
    TestBed.inject(HttpTestingController).expectOne('http://localhost:4200/api/tiendasganadoras/uploadfile')
      .flush({}, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('No se pudo completar la carga del archivo');
  });

  it('redirects to login when the upload has no session', () => {
    const fixture = TestBed.createComponent(TiendasGanadoras);
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    fixture.componentInstance.subirArchivo(new File(['data'], 'tiendas.csv'));
    TestBed.inject(HttpTestingController).expectOne('http://localhost:4200/api/tiendasganadoras/uploadfile')
      .flush({}, { status: 401, statusText: 'Unauthorized' });
    expect(navigate).toHaveBeenCalledWith('/login');
    expect(fixture.componentInstance.cargandoArchivo).toBe(false);
  });

  it('shows only TODAS selected with value -1 for both filters', () => {
    const fixture = TestBed.createComponent(TiendasGanadoras);
    const http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
    http.expectOne('http://localhost:4200/api/tiendasganadoras/access').flush({ loginPage: '/login' });
    fixture.detectChanges();

    http.expectNone('/api/shared/societies');
    const panel: PanelCarga = fixture.debugElement.query(By.directive(PanelCarga)).componentInstance;
    expect(panel.formulario.controls.sociedad.value).toBe(-1);
    expect(panel.formulario.controls.division.value).toBe(-1);

    for (const selector of ['#sociedad', '#division-personal']) {
      const select: HTMLSelectElement = fixture.nativeElement.querySelector(selector);
      expect(select.options.length).toBe(1);
      expect(select.options[0].textContent).toBe('(!)TODAS');
      expect(select.selectedIndex).toBe(0);
    }
  });

  it('updates processing, error and new-file state without leaving stale selections', () => {
    const fixture = TestBed.createComponent(TiendasGanadoras);
    fixture.detectChanges();
    TestBed.inject(HttpTestingController).expectOne('http://localhost:4200/api/tiendasganadoras/access')
      .flush({ loginPage: '/login' });
    fixture.detectChanges();
    const page = fixture.componentInstance;
    const panel: PanelCarga = fixture.debugElement.query(By.directive(PanelCarga)).componentInstance;
    const bar: LoadingBar = fixture.debugElement.query(By.directive(LoadingBar)).componentInstance;
    const input: HTMLInputElement = fixture.nativeElement.querySelector('input[type=file]');
    panel.formulario.controls.archivo.setValue(new File(['contenido'], 'tiendas.csv'));
    bar.setLoadingBar('Insertando datos...', 75);

    page.formStatus.setFormStatus('processing');
    fixture.detectChanges();
    expect(panel.formulario.disabled).toBe(true);
    expect(input.disabled).toBe(true);
    expect(fixture.nativeElement.querySelector('button.import-button').disabled).toBe(true);
    expect(fixture.nativeElement.textContent).toContain('Procesando...');
    expect(fixture.nativeElement.textContent).toContain('no actualice la página');
    const notice = fixture.nativeElement.querySelector('.aviso-procesamiento');
    expect(notice.getAttribute('role')).toBe('status');
    expect(notice.querySelector('strong').textContent).toBe('¡Importante!');
    expect(notice.querySelector('svg[aria-hidden="true"]')).not.toBeNull();
    let progress = fixture.nativeElement.querySelector('[role=progressbar]');
    expect(progress.classList.contains('loading-bar--animated')).toBe(true);
    expect(progress.closest('.upload-panel__footer')).not.toBeNull();
    expect(progress.closest('.upload-panel__progress').nextElementSibling.classList.contains('download-button'))
      .toBe(true);

    page.formStatus.setFormStatus('error');
    fixture.detectChanges();
    expect(panel.formulario.controls.archivo.value).toBeNull();
    expect(panel.formulario.controls.sociedad.enabled).toBe(true);
    expect(panel.formulario.controls.tercerFiltro.disabled).toBe(true);
    expect(input.disabled).toBe(false);
    expect(fixture.nativeElement.querySelector('button.import-button').disabled).toBe(true);
    expect(fixture.nativeElement.textContent).toContain('Reintentar');
    expect(fixture.nativeElement.querySelector('[aria-label="Errores de importación"]')).not.toBeNull();
    progress = fixture.nativeElement.querySelector('[role=progressbar]');
    expect(progress.classList.contains('loading-bar--error')).toBe(true);
    expect(progress.classList.contains('loading-bar--animated')).toBe(false);

    page.formStatus.setFormStatus('newfile');
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[role=progressbar]')).toBeNull();
    expect(fixture.nativeElement.querySelector('[aria-label="Errores de importación"]')).toBeNull();
    expect(fixture.nativeElement.querySelector('button.import-button').disabled).toBe(true);
  });

  it('displays the insertion error and disables retry until another file is selected', () => {
    const fixture = TestBed.createComponent(TiendasGanadoras);
    fixture.detectChanges();
    TestBed.inject(HttpTestingController).expectOne('http://localhost:4200/api/tiendasganadoras/access')
      .flush({ loginPage: '/login' });
    fixture.detectChanges();
    const page = fixture.componentInstance;
    const panel: PanelCarga = fixture.debugElement.query(By.directive(PanelCarga)).componentInstance;
    panel.formulario.controls.archivo.setValue(new File(['contenido'], 'tiendas.csv'));
    page.formStatus.setFormStatus('processing');
    page.formStatus.setErrorDetail('Detalle anterior');
    const shared = TestBed.inject(SharedService);
    shared.setCourseFlag(true);

    new InsertDataErrorService(shared, page.formStatus).idOnError();
    fixture.detectChanges();
    const button: HTMLButtonElement = fixture.nativeElement.querySelector('button.import-button');
    expect(shared.isImportInProgress()).toBe(false);
    expect(panel.formulario.controls.archivo.value).toBeNull();
    expect(button.disabled).toBe(true);
    expect(button.textContent).toContain('Reintentar');
    expect(fixture.nativeElement.querySelector('[aria-label="Errores de importación"]').textContent)
      .toContain('Error de comunicación (insert).');
    expect(fixture.nativeElement.textContent).not.toContain('Detalle anterior');
    expect(fixture.nativeElement.querySelector('[role=progressbar]').classList.contains('loading-bar--error'))
      .toBe(true);
  });

  it('keeps retry disabled without a selected file after a rejected import response', () => {
    const fixture = TestBed.createComponent(TiendasGanadoras);
    fixture.detectChanges();
    TestBed.inject(HttpTestingController).expectOne('http://localhost:4200/api/tiendasganadoras/access')
      .flush({ loginPage: '/login' });
    fixture.detectChanges();
    fixture.componentInstance.formStatus.setFormStatus('error');
    fixture.componentInstance.formStatus.enableRetry();
    fixture.detectChanges();
    const button: HTMLButtonElement = fixture.nativeElement.querySelector('button.import-button');
    expect(button.disabled).toBe(true);
    expect(button.textContent).toContain('Reintentar');
  });

  it.each([
    ['success', 'Resultado de importación'],
    ['partial', 'Resultado parcial de importación'],
  ] as const)('shows %s, clears the file and reenables the form', (status, label) => {
    const fixture = TestBed.createComponent(TiendasGanadoras);
    fixture.detectChanges();
    TestBed.inject(HttpTestingController).expectOne('http://localhost:4200/api/tiendasganadoras/access')
      .flush({ loginPage: '/login' });
    fixture.detectChanges();
    const panel: PanelCarga = fixture.debugElement.query(By.directive(PanelCarga)).componentInstance;
    panel.formulario.controls.archivo.setValue(new File(['contenido'], 'tiendas.csv'));
    fixture.componentInstance.formStatus.setFormStatus('processing');
    fixture.componentInstance.formStatus.setFormStatus(status);
    fixture.detectChanges();
    expect(panel.formulario.controls.archivo.value).toBeNull();
    expect(panel.formulario.controls.sociedad.enabled).toBe(true);
    expect(fixture.nativeElement.querySelector(`[aria-label="${label}"]`)).not.toBeNull();
    if (status === 'partial') {
      expect(fixture.nativeElement.querySelector(`[aria-label="${label}"] h2`).textContent)
        .toContain('carga parcial');
    }
    expect(fixture.nativeElement.querySelector('button.import-button').disabled).toBe(true);
    expect(fixture.nativeElement.querySelector('[role=progressbar]').classList
      .contains('loading-bar--animated')).toBe(false);
  });

  it('keeps processing controls locked for fail, as in the original handler', () => {
    const fixture = TestBed.createComponent(TiendasGanadoras);
    fixture.detectChanges();
    TestBed.inject(HttpTestingController).expectOne('http://localhost:4200/api/tiendasganadoras/access')
      .flush({ loginPage: '/login' });
    fixture.detectChanges();
    const panel: PanelCarga = fixture.debugElement.query(By.directive(PanelCarga)).componentInstance;
    panel.formulario.controls.archivo.setValue(new File(['contenido'], 'tiendas.csv'));
    fixture.componentInstance.formStatus.setFormStatus('processing');
    fixture.componentInstance.formStatus.setFormStatus('fail');
    fixture.detectChanges();
    expect(panel.formulario.controls.archivo.value).toBeNull();
    expect(panel.formulario.disabled).toBe(true);
    expect(fixture.nativeElement.querySelector('button.import-button').disabled).toBe(true);
    expect(fixture.nativeElement.textContent).toContain('Reintentar');
  });

  it('redirects to the configured login page on entry without a session', () => {
    const fixture = TestBed.createComponent(TiendasGanadoras);
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('.upload-panel')).toBeNull();
    TestBed.inject(HttpTestingController).expectOne('http://localhost:4200/api/tiendasganadoras/access')
      .flush({ loginPage: '/custom-login' }, { status: 401, statusText: 'Unauthorized' });
    expect(navigate).toHaveBeenCalledWith('/custom-login');
    expect(fixture.componentInstance.accesoPermitido).toBe(false);
  });

  it('reports unavailable access services without granting access', () => {
    const fixture = TestBed.createComponent(TiendasGanadoras);
    fixture.detectChanges();
    TestBed.inject(HttpTestingController).expectOne('http://localhost:4200/api/tiendasganadoras/access')
      .flush({}, { status: 502, statusText: 'Bad Gateway' });
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Spring Boot');
    expect(fixture.nativeElement.querySelector('.upload-panel')).toBeNull();
  });

  it('preserves the default selection and catalog options for other panels', () => {
    const fixture = TestBed.createComponent(PanelCarga);
    fixture.componentRef.setInput('sociedades', [{ value: 'sociedad', label: 'Sociedad de prueba' }]);
    fixture.componentRef.setInput('divisiones', [{ value: 'division', label: 'Division de prueba' }]);
    fixture.detectChanges();

    expect(fixture.componentInstance.formulario.controls.sociedad.value).toBeNull();
    expect(fixture.componentInstance.formulario.controls.division.value).toBeNull();
    for (const selector of ['#sociedad', '#division-personal']) {
      const select: HTMLSelectElement = fixture.nativeElement.querySelector(selector);
      expect(select.options.length).toBe(2);
      expect(select.options[0].textContent).toBe('Seleccione');
      expect(select.selectedIndex).toBe(0);
    }
  });
});

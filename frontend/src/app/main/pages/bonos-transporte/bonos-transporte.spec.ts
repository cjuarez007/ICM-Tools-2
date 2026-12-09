import { HttpErrorResponse, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import { Router, provideRouter } from '@angular/router';
import { PanelCargaBonosTransporte } from '../../components/panel-carga-bonos-transporte/panel-carga-bonos-transporte';
import { MainModule } from '../../main-module';
import { BonosTransporte } from './bonos-transporte';
import Swal from 'sweetalert2';
import { FileDownloadService } from '../../../shared/file-download/file-download.service';
import { SharedService } from '../../../shared/shared.service';
import { SuccessTableService } from '../../../shared/success-table/success-table.service';
import { ConfigService } from '../../../shared/config/config.service';
import { BonosTransporteService } from './bonos-transporte.service';
import { of, Subject, throwError } from 'rxjs';

describe('BonosTransporte', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [MainModule],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    }).compileComponents();
    const loading = TestBed.inject(ConfigService).load();
    TestBed.inject(HttpTestingController).expectOne('config/config.json').flush({
      apiUrlDev: 'http://localhost:4200/',
    });
    await loading;
    vi.spyOn(BonosTransporteService.prototype, 'checkAccess').mockReturnValue(of({ model: 'DEBUG' }));
  });

  afterEach(() => {
    const http = TestBed.inject(HttpTestingController);
    http.match((request) => request.url === '/api/shared/periods').forEach((request) => {
      if (!request.cancelled) {
        request.flush(null, { status: 204, statusText: 'No Content' });
      }
    });
    http.match((request) => request.url === 'http://localhost:4200/api/bonostransporte/personneldivisions')
      .forEach((request) => {
        if (!request.cancelled) {
          request.flush([]);
        }
      });
    http.verify();
    vi.restoreAllMocks();
  });

  it('waits for session access before loading catalogues and passes the returned model', () => {
    const access = new Subject<{ model: string }>();
    vi.mocked(BonosTransporteService.prototype.checkAccess).mockReturnValue(access);
    const fixture = TestBed.createComponent(BonosTransporte);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    expect(fixture.componentInstance.accesoPermitido).toBe(false);
    http.expectNone((request) => request.url.endsWith('/societies') || request.url === '/api/shared/periods');
    access.next({ model: 'FEMCOEPPRD' });
    access.complete();
    http.expectOne('http://localhost:4200/api/bonostransporte/societies').flush([]);
    const periods = http.expectOne((request) => request.url === '/api/shared/periods');
    expect(periods.request.params.get('model')).toBe('FEMCOEPPRD');
    periods.flush(null, { status: 204, statusText: 'No Content' });
    expect(fixture.componentInstance.accesoPermitido).toBe(true);
  });

  it('redirects an expired session to login without requesting catalogues', () => {
    vi.mocked(BonosTransporteService.prototype.checkAccess).mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 401 })),
    );
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    const fixture = TestBed.createComponent(BonosTransporte);
    fixture.detectChanges();
    expect(navigate).toHaveBeenCalledWith('/login');
    expect(fixture.componentInstance.accesoPermitido).toBe(false);
    TestBed.inject(HttpTestingController).expectNone((request) =>
      request.url.endsWith('/societies') || request.url === '/api/shared/periods');
  });

  it('shows an access error without redirecting on a server failure', () => {
    vi.mocked(BonosTransporteService.prototype.checkAccess).mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 500 })),
    );
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    const fixture = TestBed.createComponent(BonosTransporte);
    fixture.detectChanges();
    expect(navigate).not.toHaveBeenCalled();
    expect(fixture.nativeElement.textContent).toContain('No se pudo verificar el acceso');
    TestBed.inject(HttpTestingController).expectNone((request) =>
      request.url.endsWith('/societies') || request.url === '/api/shared/periods');
  });

  it('loads societies from the screen endpoint and synchronizes the selection', () => {
    const fixture = TestBed.createComponent(BonosTransporte);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.expectNone('/api/shared/societies');
    const select: HTMLSelectElement = fixture.nativeElement.querySelector('#sociedad');
    expect(select.disabled).toBe(true);
    expect(select.textContent).toContain('Cargando...');
    http.expectOne('http://localhost:4200/api/bonostransporte/societies')
      .flush([{ IDSociety: '10', Description: 'Sociedad 10' }]);
    fixture.detectChanges();
    expect(select.disabled).toBe(false);
    expect(select.options.length).toBe(2);
    expect(select.options[1].textContent).toBe('Sociedad 10');
    select.selectedIndex = 1;
    select.dispatchEvent(new Event('change'));
    expect(fixture.componentInstance.pageConfig.Society).toBe('10');
  });

  it('loads divisions for the selected society and cancels stale requests', () => {
    const fixture = TestBed.createComponent(BonosTransporte);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('http://localhost:4200/api/bonostransporte/societies').flush([]);
    const panel = fixture.debugElement.query(By.directive(PanelCargaBonosTransporte)).componentInstance as PanelCargaBonosTransporte;
    expect(panel.divisionesSeleccionadas.disabled).toBe(true);

    panel.formulario.controls.sociedad.setValue('10');
    fixture.detectChanges();
    const first = http.expectOne((r) => r.url.endsWith('/personneldivisions') && r.params.get('Society') === '10');
    expect(panel.divisionesSeleccionadas.disabled).toBe(true);
    expect(fixture.nativeElement.textContent).toContain('Cargando...');
    panel.formulario.controls.sociedad.setValue('20');
    expect(first.cancelled).toBe(true);
    const second = http.expectOne((r) => r.url.endsWith('/personneldivisions') && r.params.get('Society') === '20');
    second.flush([{ personalDivision: '01', description: 'División 1' }]);
    fixture.detectChanges();
    expect(panel.divisionesSeleccionadas.enabled).toBe(true);
    expect(panel.divisiones).toEqual([{ value: '!', label: 'Todas' }, { value: '01', label: 'División 1' }]);
    panel.divisionesSeleccionadas.setValue(['01']);
    expect(fixture.componentInstance.divisionesSeleccionadas).toEqual(['01']);
    panel.formulario.controls.sociedad.setValue(null);
    fixture.detectChanges();
    expect(panel.divisionesSeleccionadas.disabled).toBe(true);
    expect(fixture.componentInstance.divisionesSeleccionadas).toBeNull();
    expect(panel.divisiones).toEqual([]);
    http.expectNone((r) => r.url.endsWith('/personneldivisions'));
  });

  it('displays division errors and supports an empty response for a new society', () => {
    const log = vi.spyOn(console, 'error').mockImplementation(() => {});
    try {
      const fixture = TestBed.createComponent(BonosTransporte);
      fixture.detectChanges();
      const http = TestBed.inject(HttpTestingController);
      http.expectOne('http://localhost:4200/api/bonostransporte/societies').flush([]);
      const panel = fixture.debugElement.query(By.directive(PanelCargaBonosTransporte)).componentInstance as PanelCargaBonosTransporte;
      panel.formulario.controls.sociedad.setValue('10');
      http.expectOne((r) => r.url.endsWith('/personneldivisions')).flush({}, { status: 500, statusText: 'Error' });
      fixture.detectChanges();
      expect(panel.divisionesSeleccionadas.disabled).toBe(true);
      expect(fixture.nativeElement.textContent).toContain('No se pudieron cargar las divisiones');
      panel.formulario.controls.sociedad.setValue('20');
      http.expectOne((r) => r.url.endsWith('/personneldivisions')).flush([]);
      fixture.detectChanges();
      expect(panel.divisionesSeleccionadas.enabled).toBe(true);
      expect(panel.divisiones).toEqual([]);
      expect(fixture.componentInstance.errorDivisiones).toBe('');
    } finally {
      log.mockRestore();
    }
  });

  it('shows a society loading error and keeps the selector disabled', () => {
    const log = vi.spyOn(console, 'error').mockImplementation(() => {});
    try {
      const fixture = TestBed.createComponent(BonosTransporte);
      fixture.detectChanges();
      TestBed.inject(HttpTestingController)
        .expectOne('http://localhost:4200/api/bonostransporte/societies')
        .flush({}, { status: 500, statusText: 'Error' });
      fixture.detectChanges();
      const select: HTMLSelectElement = fixture.nativeElement.querySelector('#sociedad');
      expect(select.disabled).toBe(true);
      expect(select.textContent).toContain('Error al cargar');
      expect(fixture.nativeElement.textContent).toContain('No se pudieron cargar las sociedades');
      fixture.componentInstance.formStatus.setFormStatus('error');
      fixture.detectChanges();
      expect(select.disabled).toBe(true);
    } finally {
      log.mockRestore();
    }
  });

  it('loads periods with the session model and updates the selected period', () => {
    const fixture = TestBed.createComponent(BonosTransporte);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('http://localhost:4200/api/bonostransporte/societies').flush([]);
    const request = http.expectOne((candidate) => candidate.url === '/api/shared/periods');
    expect(request.request.params.get('model')).toBe('DEBUG');
    expect(request.request.params.has('limit')).toBe(false);
    expect(fixture.nativeElement.querySelector('#tercer-filtro').textContent).toContain('Cargando...');
    request.flush([{ periodId: 'P1', periodName: 'Periodo 1' }, { periodId: 'P2', periodName: 'Periodo 2' }]);
    fixture.detectChanges();
    const select: HTMLSelectElement = fixture.nativeElement.querySelector('#tercer-filtro');
    expect(select.options.length).toBe(3);
    expect(select.options[1].textContent).toBe('Periodo 1');
    select.selectedIndex = 1;
    select.dispatchEvent(new Event('change'));
    expect(fixture.componentInstance.pageConfig.Period).toBe('P1');
  });

  it('sends the model and optional period limit', () => {
    const shared = TestBed.inject(SharedService);
    const http = TestBed.inject(HttpTestingController);
    shared.loadPeriods('MODEL', 1).subscribe((periods) => expect(periods).toEqual([]));
    const request = http.expectOne((candidate) =>
      candidate.url === '/api/shared/periods' && candidate.params.get('limit') === '1');
    expect(request.request.params.get('model')).toBe('MODEL');
    request.flush(null, { status: 204, statusText: 'No Content' });
  });

  it('handles an empty period response and displays period request errors', () => {
    const http = TestBed.inject(HttpTestingController);
    const empty = TestBed.createComponent(BonosTransporte);
    empty.detectChanges();
    http.expectOne('http://localhost:4200/api/bonostransporte/societies').flush([]);
    http.expectOne((request) => request.url === '/api/shared/periods').flush(null, { status: 204, statusText: 'No Content' });
    empty.detectChanges();
    expect(empty.componentInstance.tercerFiltroOpciones).toEqual([]);
    expect(empty.componentInstance.periodosCargando).toBe(false);
    expect(empty.componentInstance.errorPeriodos).toBe('');
    empty.destroy();

    const log = vi.spyOn(console, 'error').mockImplementation(() => {});
    try {
      const failed = TestBed.createComponent(BonosTransporte);
      failed.detectChanges();
      http.expectOne('http://localhost:4200/api/bonostransporte/societies').flush([]);
      http.expectOne((request) => request.url === '/api/shared/periods').flush({}, { status: 500, statusText: 'Error' });
      failed.detectChanges();
      expect(failed.componentInstance.periodosCargando).toBe(false);
      expect(failed.nativeElement.textContent).toContain('No se pudieron cargar los periodos');
      failed.destroy();
    } finally {
      log.mockRestore();
    }
  });

  it('initializes the configuration and keeps it synchronized with the panel', () => {
    const fixture = TestBed.createComponent(BonosTransporte);
    fixture.detectChanges();
    TestBed.inject(HttpTestingController).expectOne('http://localhost:4200/api/bonostransporte/societies').flush([]);
    fixture.detectChanges();

    const page = fixture.componentInstance;
    expect(page.pageConfig).toEqual({
      FileType: 'BonosTransporte',
      Extension: '.xlsx',
      maxFileSize: 100 * 1024 * 1024,
      columns: ['Empleado', 'Fecha', 'CCNom', 'Monto', 'Motivo'],
      types: ['String', 'Date', 'String', 'Decimal', 'String'],
      LogPage: 'Bono Transporte',
      LogType: 'Validacion',
      LogBody: 'Inicia Validacion para Bono de Transporte',
      Period: '',
      Society: '',
      PersonnelDivision: '',
      LoadingValue: 20,
      File: '-1',
    });

    const panel = fixture.debugElement.query(By.directive(PanelCargaBonosTransporte)).componentInstance as PanelCargaBonosTransporte;
    expect(panel.limiteMb).toBe(100);
    const file = new File(['x'], 'bonos.xlsx');
    Object.defineProperty(file, 'size', { value: 100 * 1024 * 1024, configurable: true });
    panel.formulario.controls.archivo.setValue(file);
    expect(panel.validarArchivo()).toBe(true);
    Object.defineProperty(file, 'size', { value: 100 * 1024 * 1024 + 1 });
    expect(panel.validarArchivo()).toBe(false);
    expect(panel.mensajeArchivo).toContain('100 MB');
    panel.formulario.controls.sociedad.setValue('sociedad');
    panel.divisionesSeleccionadas.setValue([42, '43']);
    panel.formulario.controls.tercerFiltro.setValue('periodo');
    expect(page.pageConfig.Society).toBe('sociedad');
    expect(page.divisionesSeleccionadas).toEqual(['42', '43']);
    expect(page.pageConfig.Period).toBe('periodo');
    panel.formulario.controls.sociedad.setValue(null);
    expect(page.pageConfig.Society).toBe('');
    expect(page.divisionesSeleccionadas).toBeNull();
  });

  it('initially disables import and displays the division placeholder', () => {
    const fixture = TestBed.createComponent(BonosTransporte);
    fixture.detectChanges();
    TestBed.inject(HttpTestingController).expectOne('http://localhost:4200/api/bonostransporte/societies').flush([]);
    fixture.detectChanges();

    const panel = fixture.debugElement.query(By.directive(PanelCargaBonosTransporte)).componentInstance as PanelCargaBonosTransporte;
    const button: HTMLButtonElement = fixture.nativeElement.querySelector('.import-button');
    const division: HTMLElement = fixture.nativeElement.querySelector('#division-personal');
    expect(button.disabled).toBe(true);
    expect(division.textContent).toContain('Seleccione una Sociedad para continuar');
    panel.formulario.controls.archivo.setValue(new File(['x'], 'bonos.xlsx'));
    fixture.detectChanges();
    expect(button.disabled).toBe(false);
    const emit = vi.spyOn(panel.importar, 'emit');
    panel.iniciarImportacion();
    expect(emit).toHaveBeenCalledOnce();
    panel.formulario.controls.sociedad.setValue('sociedad');
    TestBed.inject(HttpTestingController).expectOne((r) => r.url.endsWith('/personneldivisions')).flush([]);
    fixture.detectChanges();
    expect(division.textContent).toContain('Seleccione');
  });

  it('removes elements with the Table id only within the page', () => {
    const fixture = TestBed.createComponent(BonosTransporte);
    fixture.detectChanges();
    TestBed.inject(HttpTestingController).expectOne('http://localhost:4200/api/bonostransporte/societies').flush([]);
    fixture.detectChanges();

    const section = document.createElement('section');
    section.innerHTML = '<p>Resultado</p><table id="Table"><tr><td>Uno</td></tr></table><table id="otra"><tr><td>Dos</td></tr></table>';
    const externalTable = document.createElement('table');
    externalTable.id = 'Table';
    fixture.nativeElement.appendChild(section);
    document.body.appendChild(externalTable);
    try {
      fixture.componentInstance.eliminarTablas();
      fixture.componentInstance.eliminarTablas();
      expect(section.querySelector('#Table')).toBeNull();
      expect(section.querySelector('#otra')).not.toBeNull();
      expect(section.querySelector('p')?.textContent).toBe('Resultado');
      expect(externalTable.isConnected).toBe(true);
    } finally {
      externalTable.remove();
      fixture.destroy();
    }
  });

  it('validates filters on import and only checks the file for valid selections', () => {
    const fixture = TestBed.createComponent(BonosTransporte);
    fixture.detectChanges();
    TestBed.inject(HttpTestingController).expectOne('http://localhost:4200/api/bonostransporte/societies').flush([]);
    fixture.detectChanges();
    const page = fixture.componentInstance;
    const panel = fixture.debugElement.query(By.directive(PanelCargaBonosTransporte)).componentInstance as PanelCargaBonosTransporte;
    const check = vi.spyOn(page, 'checkFileExistsE').mockImplementation(() => {});
    const button: HTMLButtonElement = fixture.nativeElement.querySelector('.import-button');
    panel.formulario.controls.archivo.setValue(new File(['x'], 'bonos.xlsx'));
    fixture.detectChanges();

    button.click();
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Seleccione filtros y archivo para la carga.');
    const aviso: HTMLElement = fixture.nativeElement.querySelector('.aviso-carga');
    expect(aviso.getAttribute('role')).toBe('status');
    expect(aviso.textContent).toContain('Seleccione filtros y archivo para la carga.');
    expect(aviso.querySelector('.aviso-carga__icono')?.getAttribute('aria-hidden')).toBe('true');
    expect(check).not.toHaveBeenCalled();

    panel.formulario.controls.sociedad.setValue('10');
    TestBed.inject(HttpTestingController).expectOne((r) => r.url.endsWith('/personneldivisions')).flush([]);
    button.click();
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('No existen jerarquias para la Sociedad 10');
    expect(check).not.toHaveBeenCalled();

    panel.divisionesSeleccionadas.setValue([]);
    button.click();
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Seleccione filtros y archivo para la carga.');
    panel.divisionesSeleccionadas.setValue(['A', 'B']);
    panel.formulario.controls.tercerFiltro.setValue('-1');
    button.click();
    expect(check).not.toHaveBeenCalled();

    panel.formulario.controls.tercerFiltro.setValue('2025');
    page.subirArchivo(panel.formulario.controls.archivo.value!);
    TestBed.inject(HttpTestingController).expectOne('http://localhost:4200/api/bonostransporte/uploadfile')
      .flush({ d: true, r: 'Archivo cargado correctamente' });
    button.click();
    fixture.detectChanges();
    expect(check).toHaveBeenCalledOnce();
    expect(page.mensajeCarga).toBe('');
    expect(fixture.nativeElement.querySelector('.aviso-carga')).toBeNull();
    expect(page.pageConfig.Society).toBe('10');
    expect(page.pageConfig.Period).toBe('2025');
    expect(page.divisionesSeleccionadas).toEqual(['A', 'B']);
  });

  it('only imports the selected file after a successful upload and uses its extension', () => {
    const fixture = TestBed.createComponent(BonosTransporte);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('http://localhost:4200/api/bonostransporte/societies').flush([]);
    const page = fixture.componentInstance;
    page.pageConfig.Society = '10';
    page.pageConfig.Period = '2025';
    page.divisionesSeleccionadas = ['01'];
    const check = vi.spyOn(page, 'checkFileExistsE').mockImplementation(() => {});
    const file = new File(['x'], 'bonos.CSV');
    page.subirArchivo(file);
    const upload = http.expectOne('http://localhost:4200/api/bonostransporte/uploadfile');
    expect(page.cargandoArchivo).toBe(true);
    page.startImport(file);
    expect(check).not.toHaveBeenCalled();
    upload.flush({ d: true, r: 'OK' });
    expect(page.cargandoArchivo).toBe(false);
    expect(page.pageConfig.Extension).toBe('.csv');
    page.startImport(new File(['x'], 'otro.csv'));
    expect(check).not.toHaveBeenCalled();
    page.startImport(file);
    expect(check).toHaveBeenCalledOnce();

    page.subirArchivo(new File(['x'], 'nuevo.xlsx'));
    http.expectOne('http://localhost:4200/api/bonostransporte/uploadfile')
      .flush({}, { status: 500, statusText: 'Error' });
    page.startImport(file);
    expect(check).toHaveBeenCalledOnce();
    expect(page.mensajeCarga).toContain('cargar correctamente');
  });

  it('uploads the file selected in the panel and disables controls while uploading', () => {
    const fixture = TestBed.createComponent(BonosTransporte);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('http://localhost:4200/api/bonostransporte/societies').flush([]);
    const input: HTMLInputElement = fixture.nativeElement.querySelector('input[type=file]');
    const file = new File(['datos'], 'bonos.xlsx');
    Object.defineProperty(input, 'files', { configurable: true, value: { item: () => file } });
    input.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    expect(input.disabled).toBe(true);
    expect((fixture.nativeElement.querySelector('.import-button') as HTMLButtonElement).disabled).toBe(true);
    const upload = http.expectOne('http://localhost:4200/api/bonostransporte/uploadfile');
    expect(upload.request.body.get('file')).toBe(file);
    upload.flush({ d: true, r: 'OK' });
    fixture.detectChanges();
    expect(input.disabled).toBe(false);
  });

  it('shows an empty file in the problem panel and permits retry with a valid file', () => {
    const fixture = TestBed.createComponent(BonosTransporte);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('http://localhost:4200/api/bonostransporte/societies').flush([]);
    http.expectOne((request) => request.url === '/api/shared/periods').flush([]);
    const input: HTMLInputElement = fixture.nativeElement.querySelector('input[type=file]');
    for (const name of ['bonos.csv', 'bonos.xlsx']) {
      const file = new File([], name);
      Object.defineProperty(input, 'files', { configurable: true, value: { item: () => file } });
      input.dispatchEvent(new Event('change'));
      fixture.detectChanges();
      const panel: HTMLElement = fixture.nativeElement.querySelector('.resultado-carga--error');
      expect(panel.textContent).toContain('Detalle de problemas');
      expect(panel.textContent).toContain('Por favor ajuste el archivo');
      expect(panel.textContent).toContain('El archivo no puede estar vacío.');
      expect(panel.querySelector('.archivo-error-icono')).not.toBeNull();
      expect(fixture.nativeElement.querySelector('.file-validation')).toBeNull();
      http.expectNone('http://localhost:4200/api/bonostransporte/uploadfile');
    }
    http.expectNone('http://localhost:4200/api/bonostransporte/insertData');
    const valid = new File(['datos'], 'bonos.csv');
    Object.defineProperty(input, 'files', { configurable: true, value: { item: () => valid } });
    input.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('.resultado-carga--error')).toBeNull();
    http.expectOne('http://localhost:4200/api/bonostransporte/uploadfile').flush({ d: true, r: 'OK' });
    expect(fixture.componentInstance.errorSeleccionArchivo).toBe(false);
  });

  it('shows invalid extensions in the problem panel and resets it for a valid file', () => {
    const fixture = TestBed.createComponent(BonosTransporte);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('http://localhost:4200/api/bonostransporte/societies').flush([]);
    http.expectOne((request) => request.url === '/api/shared/periods').flush([]);
    const input: HTMLInputElement = fixture.nativeElement.querySelector('input[type=file]');
    const select = (file: File) => {
      Object.defineProperty(input, 'files', { configurable: true, value: { item: () => file } });
      input.dispatchEvent(new Event('change'));
      fixture.detectChanges();
    };

    select(new File(['datos'], 'bonos.txt'));
    let panel: HTMLElement = fixture.nativeElement.querySelector('.resultado-carga--error');
    expect(panel.textContent).toContain('Detalle de problemas');
    expect(panel.textContent).toContain('Por favor ajuste el archivo');
    expect(panel.textContent).toContain('Error al cargar el archivo: Tipo de archivo inválido (Solo .xlsx y .csv).');
    expect(panel.querySelector('.archivo-error-icono')).not.toBeNull();
    expect(fixture.nativeElement.querySelector('.file-validation')).toBeNull();
    http.expectNone('http://localhost:4200/api/bonostransporte/uploadfile');
    http.expectNone('/api/files/checkexists');

    select(new File([], 'bonos.csv'));
    panel = fixture.nativeElement.querySelector('.resultado-carga--error');
    expect(panel.textContent).toContain('El archivo no puede estar vacío.');
    expect(panel.textContent).not.toContain('Tipo de archivo inválido');

    select(new File(['datos'], 'bonos.xlsx'));
    expect(fixture.nativeElement.querySelector('.resultado-carga--error')).toBeNull();
    http.expectOne('http://localhost:4200/api/bonostransporte/uploadfile').flush({ d: true, r: 'OK' });
    expect(fixture.componentInstance.errorSeleccionArchivo).toBe(false);
  });

  it('shows oversized files in the problem panel and allows a file at the limit', () => {
    const fixture = TestBed.createComponent(BonosTransporte);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('http://localhost:4200/api/bonostransporte/societies').flush([]);
    http.expectOne((request) => request.url === '/api/shared/periods').flush([]);
    const input: HTMLInputElement = fixture.nativeElement.querySelector('input[type=file]');
    const limit = 100 * 1024 * 1024;
    for (const name of ['bonos.csv', 'bonos.xlsx']) {
      const file = new File(['datos'], name);
      Object.defineProperty(file, 'size', { value: limit + 1 });
      Object.defineProperty(input, 'files', { configurable: true, value: { item: () => file } });
      input.dispatchEvent(new Event('change'));
      fixture.detectChanges();
      const panel: HTMLElement = fixture.nativeElement.querySelector('.resultado-carga--error');
      expect(panel.textContent).toContain('Detalle de problemas');
      expect(panel.textContent).toContain('Por favor ajuste el archivo');
      expect(panel.textContent).toContain('El archivo supera el límite de 100 MB.');
      expect(panel.querySelector('.archivo-error-icono')).not.toBeNull();
      expect(fixture.nativeElement.querySelector('.file-validation')).toBeNull();
      http.expectNone('http://localhost:4200/api/bonostransporte/uploadfile');
      http.expectNone('http://localhost:4200/api/bonostransporte/insertData');
    }

    const file = new File(['datos'], 'bonos.csv');
    Object.defineProperty(file, 'size', { value: limit });
    Object.defineProperty(input, 'files', { configurable: true, value: { item: () => file } });
    input.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('.resultado-carga--error')).toBeNull();
    http.expectOne('http://localhost:4200/api/bonostransporte/uploadfile').flush({ d: true, r: 'OK' });
    expect(fixture.componentInstance.errorSeleccionArchivo).toBe(false);
  });

  it('redirects to login when the upload session has expired', () => {
    const fixture = TestBed.createComponent(BonosTransporte);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('http://localhost:4200/api/bonostransporte/societies').flush([]);
    const page = fixture.componentInstance;
    const router = TestBed.inject(Router);
    const navigate = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
    page.subirArchivo(new File(['x'], 'bonos.xlsx'));
    http.expectOne('http://localhost:4200/api/bonostransporte/uploadfile')
      .flush({}, { status: 401, statusText: 'Unauthorized' });
    expect(navigate).toHaveBeenCalledWith('/login');
    expect(page.cargandoArchivo).toBe(false);
  });

  it('allows selecting and clearing multiple divisions without closing the list', async () => {
    const fixture = TestBed.createComponent(BonosTransporte);
    fixture.detectChanges();
    TestBed.inject(HttpTestingController).expectOne('http://localhost:4200/api/bonostransporte/societies').flush([]);
    fixture.detectChanges();

    const panel = fixture.debugElement.query(By.directive(PanelCargaBonosTransporte)).componentInstance as PanelCargaBonosTransporte;
    panel.formulario.controls.sociedad.setValue('sociedad');
    TestBed.inject(HttpTestingController).expectOne((r) => r.url.endsWith('/personneldivisions')).flush([
      { personalDivision: '01', description: 'Division 1' },
      { personalDivision: '02', description: 'Division 2' },
    ]);
    fixture.detectChanges();
    const trigger: HTMLElement = fixture.nativeElement.querySelector('#division-personal .mat-mdc-select-trigger');
    trigger.click();
    fixture.detectChanges();
    await fixture.whenStable();
    const options = document.querySelectorAll<HTMLElement>('.cdk-overlay-container mat-option');
    expect(options.length).toBe(3);
    expect(options[0].textContent).toContain('Todas');
    options[0].click();
    fixture.detectChanges();
    expect(fixture.componentInstance.divisionesSeleccionadas).toEqual(['!']);
    options[0].click();
    fixture.detectChanges();
    expect(document.querySelectorAll('.cdk-overlay-container mat-option').length).toBe(3);
    options[1].click();
    fixture.detectChanges();
    options[2].click();
    fixture.detectChanges();
    expect(fixture.componentInstance.divisionesSeleccionadas).toEqual(['01', '02']);
    const clear: HTMLButtonElement = fixture.nativeElement.querySelector('[aria-label="Limpiar divisiones"]');
    clear.click();
    fixture.detectChanges();
    expect(fixture.componentInstance.divisionesSeleccionadas).toEqual([]);
    panel.setFormStatus('processing');
    expect(panel.divisionesSeleccionadas.disabled).toBe(true);
    panel.setFormStatus('success');
    expect(panel.divisionesSeleccionadas.enabled).toBe(true);
    fixture.destroy();
  });

  it('checks and validates the file before invoking the insert callback', () => {
    const fixture = TestBed.createComponent(BonosTransporte);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('http://localhost:4200/api/bonostransporte/societies').flush([]);
    fixture.detectChanges();
    const page = fixture.componentInstance;
    const insert = vi.spyOn(page, 'insertData').mockImplementation(() => {});
    page.pageConfig.File = 'previous-report';

    page.checkFileExistsE();
    const check = http.expectOne('/api/files/checkexists');
    expect(check.request.body).toEqual({ FileType: 'BonosTransporte', Extension: '.xlsx' });
    expect(insert).not.toHaveBeenCalled();
    check.flush({ d: true });
    const validation = http.expectOne('/api/files/validate');
    expect(validation.request.body.columns).toEqual(page.pageConfig.columns);
    expect(validation.request.body.types).toEqual(page.pageConfig.types);
    expect(validation.request.body.LogPage).toBe(page.pageConfig.LogPage);
    expect(page.pageConfig.File).toBe('-1');
    expect(insert).not.toHaveBeenCalled();
    validation.flush({ d: true });
    expect(insert).toHaveBeenCalledOnce();
    http.expectNone('http://localhost:4200/api/bonostransporte/insertData');
  });

  it.each(['check', 'validation'])('activates the displayed error table after a %s failure', (stage) => {
    const fixture = TestBed.createComponent(BonosTransporte);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('http://localhost:4200/api/bonostransporte/societies').flush([]);
    http.expectOne((request) => request.url === '/api/shared/periods').flush([]);
    const tableService = TestBed.inject(SuccessTableService);
    const activate = vi.spyOn(tableService, 'activateTable').mockImplementation(() => new Promise(() => {}));
    const page = fixture.componentInstance;
    page.checkFileExistsE();
    const check = http.expectOne('/api/files/checkexists');
    const failure = { d: '<table><tr><td>Problema</td><td>Detalle</td></tr></table>' };
    if (stage === 'check') {
      check.flush(failure);
      http.expectNone('/api/files/validate');
    } else {
      check.flush({ d: true });
      http.expectOne('/api/files/validate').flush(failure);
    }
    expect(activate).toHaveBeenCalledOnce();
    const table: HTMLTableElement = fixture.nativeElement.querySelector('[aria-label="Errores de importación"] table');
    expect(table).not.toBeNull();
    expect(activate).toHaveBeenCalledWith(table);
    fixture.destroy();
  });

  it.each(['missing', 'invalid', 'communication'])('does not insert for a %s file check result', (result) => {
    const fixture = TestBed.createComponent(BonosTransporte);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('http://localhost:4200/api/bonostransporte/societies').flush([]);
    http.expectOne((request) => request.url === '/api/shared/periods').flush([]);
    fixture.detectChanges();
    const page = fixture.componentInstance;
    page.lote = 123;
    const insert = vi.spyOn(page, 'insertData');
    const log = vi.spyOn(console, 'error').mockImplementation(() => {});
    try {
      page.checkFileExistsE();
      const check = http.expectOne('/api/files/checkexists');
      if (result === 'communication') {
        check.flush({}, { status: 500, statusText: 'Error' });
      } else if (result === 'missing') {
        check.flush({ d: false, m: 'Archivo inexistente' });
        http.expectNone('/api/files/validate');
      } else {
        check.flush({ d: true });
        http.expectOne('/api/files/validate').flush({ d: 'Formato incorrecto' });
      }
      fixture.detectChanges();
      expect(insert).not.toHaveBeenCalled();
      expect(page.lote).toBeNull();
      expect(page.formStatus.status()).toBe('error');
      const errorPanel = fixture.nativeElement.querySelector('[aria-label="Errores de importación"]');
      expect(errorPanel).not.toBeNull();
      expect(errorPanel.textContent).not.toContain('Lote #123');
    } finally {
      log.mockRestore();
    }
  });

  it('posts the selected filters without a custom token header and continues with the lot', () => {
    const fixture = TestBed.createComponent(BonosTransporte);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('http://localhost:4200/api/bonostransporte/societies').flush([]);
    http.expectOne((request) => request.url === '/api/shared/periods').flush([]);
    fixture.detectChanges();
    const page = fixture.componentInstance;
    page.pageConfig.Period = '2026';
    page.pageConfig.Society = '10';
    page.divisionesSeleccionadas = ['01', '02'];
    const validate = vi.spyOn(page, 'validateInfo').mockImplementation(() => {});
    page.insertData();
    const request = http.expectOne('http://localhost:4200/api/bonostransporte/insertData');
    expect(request.request.method).toBe('POST');
    expect(request.request.headers.has('X-XSRF-Token')).toBe(false);
    expect(request.request.body).toEqual({
      Period: '2026', Society: '10', PersonnelDivision: '01,02',
      FileType: 'BonosTransporte', Extension: '.xlsx',
    });
    request.flush({ d: { Success: true }, lote: 123, f: null });
    fixture.detectChanges();
    expect(page.lote).toBe(123);
    expect(fixture.nativeElement.textContent).not.toContain('Lote #123');
    expect(validate).toHaveBeenCalledOnce();
    http.expectNone('http://localhost:4200/api/bonostransporte/ValidateInfo');
  });

  it('shows an unsuccessful insert response without continuing validation', () => {
    const fixture = TestBed.createComponent(BonosTransporte);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('http://localhost:4200/api/bonostransporte/societies').flush([]);
    http.expectOne((request) => request.url === '/api/shared/periods').flush([]);
    fixture.detectChanges();
    const page = fixture.componentInstance;
    const validate = vi.spyOn(page, 'validateInfo');
    page.insertData();
    http.expectOne('http://localhost:4200/api/bonostransporte/insertData').flush({ d: 'No se encontraron filas válidas para insertar.' });
    fixture.detectChanges();
    expect(page.formStatus.status()).toBe('error');
    expect(fixture.nativeElement.textContent).toContain('No se encontraron filas válidas');
    expect(fixture.nativeElement.querySelector('[aria-label="Errores de importación"]').textContent)
      .toContain('Por favor ajuste el archivo de acuerdo a los problemas detectados y vuelva a intentar la carga.');
    expect(validate).not.toHaveBeenCalled();
  });

  it.each([400, 500])('handles HTTP %s and only shows the modal for LIMIT_EXCEED on 400', async (status) => {
    const fixture = TestBed.createComponent(BonosTransporte);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('http://localhost:4200/api/bonostransporte/societies').flush([]);
    fixture.detectChanges();
    const page = fixture.componentInstance;
    const validate = vi.spyOn(page, 'validateInfo');
    const modal = vi.spyOn(Swal, 'fire').mockResolvedValue({ isConfirmed: true, isDenied: false, isDismissed: false });
    try {
      page.insertData();
      http.expectOne('http://localhost:4200/api/bonostransporte/insertData').flush('LIMIT_EXCEED', { status, statusText: 'Error' });
      await fixture.whenStable();
      expect(page.formStatus.status()).toBe('error');
      expect(validate).not.toHaveBeenCalled();
      if (status === 400) {
        await vi.waitFor(() => expect(modal).toHaveBeenCalledOnce());
      } else {
        expect(modal).not.toHaveBeenCalled();
      }
    } finally {
      modal.mockRestore();
    }
  });

  it('finishes at 100 percent after inserting and validating without conflicts', () => {
    const fixture = TestBed.createComponent(BonosTransporte);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('http://localhost:4200/api/bonostransporte/societies').flush([]);
    http.expectOne((request) => request.url === '/api/shared/periods').flush([]);
    fixture.detectChanges();
    const page = fixture.componentInstance;
    const shared = TestBed.inject(SharedService);
    shared.setCourseFlag(true);
    page.insertData();
    http.expectOne('http://localhost:4200/api/bonostransporte/insertData').flush({ d: { Success: true }, lote: 55 });
    const validation = http.expectOne('http://localhost:4200/api/bonostransporte/ValidateInfo');
    expect(validation.request.method).toBe('POST');
    expect(validation.request.body).toBeNull();
    expect(validation.request.headers.has('X-XSRF-Token')).toBe(false);
    validation.flush({ d: { Success: true, HasConflicts: false } });
    fixture.detectChanges();
    expect(page.formStatus.status()).toBe('success');
    expect(shared.isImportInProgress()).toBe(false);
    expect(fixture.nativeElement.textContent).toContain('Importación Completa 100%');
    expect(fixture.nativeElement.textContent).toContain('Confirmación de Carga Exitosa de Bonos de Transporte');
    expect(fixture.nativeElement.querySelector('[aria-label="Resultado de importación"] h2').textContent)
      .toContain('Lote #55');
    const successPanel: HTMLElement = fixture.nativeElement.querySelector('[aria-label="Resultado de importación"]');
    expect(successPanel.textContent)
      .toContain('La carga fue realizada con éxito, para seguimiento del lote puede revisar el reporte de historial de cargas.');
    const historyLink = successPanel.querySelector<HTMLAnchorElement>('a');
    expect(historyLink?.textContent).toBe('reporte de historial de cargas');
    expect(historyLink?.getAttribute('href')).toBe('/BonosTransporteHistorial');
  });

  it('renders conflict HTML, activates the table and downloads the report', async () => {
    const fixture = TestBed.createComponent(BonosTransporte);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('http://localhost:4200/api/bonostransporte/societies').flush([]);
    http.expectOne((request) => request.url === '/api/shared/periods').flush([]);
    fixture.detectChanges();
    const download = vi.spyOn(fixture.debugElement.injector.get(FileDownloadService), 'downloadAndDeleteFile')
      .mockResolvedValue(undefined);
    try {
      fixture.componentInstance.insertData();
      http.expectOne('http://localhost:4200/api/bonostransporte/insertData')
        .flush({ d: { Success: true }, lote: 123 });
      http.expectOne('http://localhost:4200/api/bonostransporte/ValidateInfo').flush({
        d: {
          Success: true, HasConflicts: true, DownloadId: 'Reporte.xlsx',
          Html: '<table id="Table"><thead><tr><th>Mensaje</th></tr></thead><tbody><tr><td>Empleado inválido</td></tr></tbody></table>',
        },
      });
      await vi.waitFor(() => {
        expect(fixture.nativeElement.querySelector('.dt-container')).not.toBeNull();
      });
      expect(fixture.componentInstance.formStatus.status()).toBe('error');
      expect(fixture.nativeElement.querySelector('[aria-label="Errores de importación"] h2').textContent)
        .toContain('Detalle de problemas - Lote #123');
      expect(fixture.nativeElement.textContent).toContain('Empleado inválido');
      expect(download).toHaveBeenCalledWith('Reporte.xlsx');
    } finally {
      download.mockRestore();
      fixture.destroy();
    }
  });

  it('shows the lot in the warning panel and clears it for a new file', () => {
    const fixture = TestBed.createComponent(BonosTransporte);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('http://localhost:4200/api/bonostransporte/societies').flush([]);
    http.expectOne((request) => request.url === '/api/shared/periods').flush([]);
    const page = fixture.componentInstance;
    page.lote = 123;
    page.formStatus.setFormStatus('partial');
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[aria-label="Resultado parcial de importación"] h2').textContent)
      .toContain('Lote #123');
    page.manejarArchivoInvalido('El archivo no puede estar vacío.');
    fixture.detectChanges();
    expect(page.lote).toBeNull();
    expect(fixture.nativeElement.querySelector('[aria-label="Errores de importación"] h2').textContent)
      .toBe('Detalle de problemas');

    page.lote = 456;
    page.subirArchivo(new File(['datos'], 'bonos.csv'));
    http.expectOne('http://localhost:4200/api/bonostransporte/uploadfile').flush({ d: true, r: 'OK' });
    expect(page.lote).toBeNull();
  });

  it('surfaces report download failures and keeps the conflict result', async () => {
    const fixture = TestBed.createComponent(BonosTransporte);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('http://localhost:4200/api/bonostransporte/societies').flush([]);
    fixture.detectChanges();
    const download = vi.spyOn(fixture.debugElement.injector.get(FileDownloadService), 'downloadAndDeleteFile')
      .mockRejectedValue(new Error('download failed'));
    const log = vi.spyOn(console, 'error').mockImplementation(() => {});
    try {
      fixture.componentInstance.validateInfo();
      http.expectOne('http://localhost:4200/api/bonostransporte/ValidateInfo').flush({
        d: { Success: true, HasConflicts: true, Html: 'Conflictos encontrados', DownloadId: 'Reporte.xlsx' },
      });
      await vi.waitFor(() => expect(fixture.componentInstance.formStatus.errorDetail()).toContain('No se pudo descargar'));
      expect(fixture.componentInstance.formStatus.errorMessage()).toBe('Conflictos encontrados');
      expect(fixture.componentInstance.formStatus.status()).toBe('error');
    } finally {
      download.mockRestore();
      log.mockRestore();
    }
  });

  it('handles a rejected validation without downloading a report', () => {
    const fixture = TestBed.createComponent(BonosTransporte);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('http://localhost:4200/api/bonostransporte/societies').flush([]);
    fixture.detectChanges();
    fixture.componentInstance.validateInfo();
    http.expectOne('http://localhost:4200/api/bonostransporte/ValidateInfo').flush({ d: { Success: false } });
    expect(fixture.componentInstance.formStatus.status()).toBe('error');
    http.expectNone((request) => request.url.startsWith('/api/files/download'));
  });

  it.each([400, 500])('handles validation HTTP %s and the attempt limit modal', async (status) => {
    const fixture = TestBed.createComponent(BonosTransporte);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('http://localhost:4200/api/bonostransporte/societies').flush([]);
    fixture.detectChanges();
    const modal = vi.spyOn(Swal, 'fire').mockResolvedValue({ isConfirmed: true, isDenied: false, isDismissed: false });
    try {
      fixture.componentInstance.validateInfo();
      http.expectOne('http://localhost:4200/api/bonostransporte/ValidateInfo').flush('LIMIT_EXCEED', { status, statusText: 'Error' });
      await fixture.whenStable();
      expect(fixture.componentInstance.formStatus.status()).toBe('error');
      if (status === 400) {
        await vi.waitFor(() => expect(modal).toHaveBeenCalledOnce());
      } else {
        expect(modal).not.toHaveBeenCalled();
      }
    } finally {
      modal.mockRestore();
    }
  });
});

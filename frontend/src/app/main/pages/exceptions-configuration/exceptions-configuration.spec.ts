import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import { MainModule } from '../../main-module';
import { PanelCarga } from '../../components/panel-carga/panel-carga';
import { ExceptionsConfiguration } from './exceptions-configuration';

describe('ExceptionsConfiguration', () => {
  const endpoint = '/api/excepciones/configuracion/exceptionconfig';
  const tabla = "<table id='Table'><thead><tr><th>Plaza</th><th>Distrito</th><th>CCNom</th>"
    + "<th>Función</th><th>Monto máximo</th><th>Permite negativo</th><th>Activo</th></tr></thead>"
    + "<tbody><tr><td>P1</td><td>D1</td><td>W1</td><td>J1</td><td>$ 100.25</td>"
    + "<td><span>true</span><i class='fas fa-flag text-success'></i></td>"
    + "<td><span>false</span><i class='fas fa-flag text-danger'></i></td></tr></tbody></table>";

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [MainModule],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
  });

  afterEach(() => TestBed.inject(HttpTestingController).verify());

  function prepararPantalla() {
    const fixture = TestBed.createComponent(ExceptionsConfiguration);
    const http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
    http.expectOne('/api/shared/societies').flush([{ IDSociety: 'S1', Description: 'Sociedad 1' }]);
    fixture.detectChanges();
    const panel = fixture.debugElement.query(By.directive(PanelCarga)).injector.get(PanelCarga);
    return { fixture, http, panel };
  }

  function seleccionarFiltros(panel: PanelCarga, http: HttpTestingController) {
    panel.formulario.controls.sociedad.setValue('S1');
    http.expectOne(request => request.url === '/api/shared/personneldivisions')
      .flush({ l: [{ PersonnelDivisionValue: 'D1', PersonnelDivisionName: 'División 1' }] });
    panel.formulario.controls.division.setValue('D1');
  }

  it('posts only the selected filters and displays r as a searchable exportable table without a progress bar', async () => {
    const { fixture, http, panel } = prepararPantalla();
    seleccionarFiltros(panel, http);
    fixture.detectChanges();
    const button: HTMLButtonElement = fixture.nativeElement.querySelector('button.action-button');
    button.click();
    fixture.detectChanges();
    expect(panel.procesando).toBe(true);
    expect(button.disabled).toBe(true);
    expect(fixture.nativeElement.querySelector('app-loading-bar')).toBeNull();
    fixture.componentInstance.mostrarReporte();
    const consulta = http.expectOne(endpoint);
    expect(consulta.request.method).toBe('POST');
    expect(consulta.request.body).toEqual({ Society: 'S1', PersonnelDivision: 'D1' });
    consulta.flush({ d: true, r: tabla });
    fixture.detectChanges();

    expect(fixture.componentInstance.formStatus.status()).toBe('success');
    expect(fixture.componentInstance.cargando()).toBe(false);
    expect(panel.procesando).toBe(false);
    expect(button.disabled).toBe(false);
    await vi.waitFor(() => {
      fixture.detectChanges();
      const result: HTMLElement = fixture.nativeElement.querySelector('.resultado-carga__contenido');
      expect(result.textContent).toContain('$ 100.25');
      expect(result.querySelector('.filtros-reporte')?.textContent).toContain('Filtros:');
      const filtros = Array.from(result.querySelectorAll('.filtros-reporte__etiqueta'));
      expect(filtros.map(filtro => filtro.textContent?.trim())).toEqual(['Sociedad S1', 'División de Personal D1']);
      expect(Array.from(result.querySelectorAll('.filtros-reporte__valor')).map(valor => valor.textContent))
        .toEqual(['S1', 'D1']);
      expect(result.querySelector('.buttons-copy')).not.toBeNull();
      expect(result.querySelector('.buttons-excel')).not.toBeNull();
      expect(result.querySelector('.dt-search input')).not.toBeNull();
      const headers = Array.from(result.querySelectorAll('thead th')).map(th => th.textContent?.trim());
      expect(headers).toEqual(['CCNom', 'Función', 'Monto máximo', 'Permite negativo', 'Activo']);
      expect(result.querySelector('tbody tr')?.children).toHaveLength(5);
    });
    const { default: DataTable } = await import('datatables.net-buttons-dt');
    const api = new DataTable.Api(fixture.nativeElement.querySelector('table'));
    expect(api.column(0).visible()).toBe(false);
    expect(api.column(1).visible()).toBe(false);
    expect(api.column(2).visible()).toBe(true);
    fixture.destroy();
  });

  it('keeps the displayed filters tied to the successful query and removes them on a new empty result', () => {
    const { fixture, http, panel } = prepararPantalla();
    seleccionarFiltros(panel, http);
    fixture.componentInstance.mostrarReporte();
    http.expectOne(endpoint).flush({ d: true, r: tabla });
    fixture.detectChanges();

    panel.formulario.controls.division.setValue('D2');
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('.filtros-reporte').textContent).toContain('D1');
    expect(fixture.nativeElement.querySelector('.filtros-reporte').textContent).not.toContain('D2');

    fixture.componentInstance.mostrarReporte();
    http.expectOne(endpoint).flush({ d: false });
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('.filtros-reporte')).toBeNull();
  });

  it('displays filter values as text rather than HTML', () => {
    const { fixture, http, panel } = prepararPantalla();
    seleccionarFiltros(panel, http);
    panel.formulario.controls.division.setValue('D<&> <b>texto</b>');
    fixture.componentInstance.mostrarReporte();
    http.expectOne(endpoint).flush({ d: true, r: tabla });
    fixture.detectChanges();
    const filters: HTMLElement = fixture.nativeElement.querySelector('.filtros-reporte');
    expect(filters.textContent).toContain('D<&> <b>texto</b>');
    expect(filters.querySelector('b')).toBeNull();
  });

  it('shows a warning for missing filters without sending a request and clears it on a valid query', () => {
    const { fixture, http, panel } = prepararPantalla();
    const button: HTMLButtonElement = fixture.nativeElement.querySelector('button.action-button');
    expect(button.disabled).toBe(false);
    button.click();
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('.aviso-filtros[role=alert]').textContent)
      .toContain('Por favor seleccione Sociedad y División de Personal.');
    expect(fixture.nativeElement.querySelector('.resultado-carga--error')).toBeNull();
    expect(fixture.componentInstance.formStatus.errorMessage()).toBe('');
    expect(panel.procesando).toBe(false);
    http.expectNone(endpoint);

    seleccionarFiltros(panel, http);
    panel.formulario.controls.division.setValue(null);
    button.click();
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('.aviso-filtros')).not.toBeNull();
    http.expectNone(endpoint);

    panel.formulario.controls.division.setValue('D1');
    button.click();
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('.aviso-filtros')).toBeNull();
    http.expectOne(endpoint).flush({ d: true, r: '<p>Configuración</p>' });
  });

  it('rejects the legacy unselected value and clears the previous report', () => {
    const { fixture, http, panel } = prepararPantalla();
    seleccionarFiltros(panel, http);
    panel.formulario.controls.division.setValue(-1);
    fixture.componentInstance.mensaje.set(tabla);
    fixture.componentInstance.mostrarReporte();
    expect(fixture.componentInstance.mensaje()).toBe('');
    expect(fixture.componentInstance.formStatus.status()).toBe('newfile');
    expect(fixture.componentInstance.avisoFiltros()).toContain('seleccione Sociedad y División');
    http.expectNone(endpoint);
  });

  it('shows an empty-result notice and allows another query', () => {
    const { fixture, http, panel } = prepararPantalla();
    seleccionarFiltros(panel, http);
    fixture.componentInstance.mostrarReporte();
    http.expectOne(endpoint).flush({ d: false });
    fixture.detectChanges();
    expect(fixture.componentInstance.formStatus.errorMessage()).toContain('No existe configuración');
    expect(fixture.nativeElement.textContent).toContain('Sociedad S1, División de Personal D1');
    expect(fixture.componentInstance.mensaje()).toBe('');
    expect(panel.procesando).toBe(false);
    fixture.componentInstance.mostrarReporte();
    http.expectOne(endpoint).flush({ d: false });
  });

  it('reports HTTP failures as text, clears loading and allows retry', () => {
    const { fixture, http, panel } = prepararPantalla();
    seleccionarFiltros(panel, http);
    fixture.componentInstance.mostrarReporte();
    http.expectOne(endpoint).flush({ error: '<script>detalle</script>' }, { status: 500, statusText: 'Error' });
    fixture.detectChanges();
    expect(fixture.componentInstance.formStatus.status()).toBe('error');
    expect(fixture.nativeElement.textContent).toContain('<script>detalle</script>');
    expect(fixture.nativeElement.querySelector('script')).toBeNull();
    expect(fixture.componentInstance.cargando()).toBe(false);
    expect(panel.procesando).toBe(false);
    fixture.componentInstance.mostrarReporte();
    http.expectOne(endpoint).flush('Session Expired or User Not Authenticated', { status: 400, statusText: 'Bad Request' });
    expect(fixture.componentInstance.formStatus.errorDetail()).toContain('Session Expired');
    panel.formulario.controls.division.setValue(null);
    fixture.componentInstance.mostrarReporte();
    expect(fixture.componentInstance.formStatus.errorDetail()).toBe('');
    http.expectNone(endpoint);
  });

  it('does not treat a success response without HTML as a completed report', () => {
    const { fixture, http, panel } = prepararPantalla();
    seleccionarFiltros(panel, http);
    fixture.componentInstance.mostrarReporte();
    http.expectOne(endpoint).flush({ d: true });
    expect(fixture.componentInstance.formStatus.status()).toBe('error');
    expect(fixture.componentInstance.formStatus.errorMessage()).toContain('no contiene una tabla válida');
    expect(fixture.componentInstance.cargando()).toBe(false);
  });

  it('cancels a pending query when the screen is destroyed', () => {
    const { fixture, http, panel } = prepararPantalla();
    seleccionarFiltros(panel, http);
    fixture.componentInstance.mostrarReporte();
    const consulta = http.expectOne(endpoint);
    fixture.destroy();
    expect(consulta.cancelled).toBe(true);
    expect(fixture.componentInstance.cargando()).toBe(false);
  });
});

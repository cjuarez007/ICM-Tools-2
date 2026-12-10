import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import { MainModule } from '../../main-module';
import { PanelCarga } from '../../components/panel-carga/panel-carga';
import { ExceptionsReportHistory } from './exceptions-report-history';

describe('ExceptionsReportHistory: validación de filtros', () => {
  const endpoint = '/api/excepciones/selectexceptionshistory';

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [MainModule],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
  });

  afterEach(() => TestBed.inject(HttpTestingController).verify());

  function prepararPantalla() {
    const fixture = TestBed.createComponent(ExceptionsReportHistory);
    const http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
    http.expectOne(request => request.url === '/api/shared/periods')
      .flush({ l: [{ value: 'P1', label: 'Periodo 1' }] });
    http.expectOne('/api/shared/societies').flush([{ IDSociety: 'S1', Description: 'Sociedad 1' }]);
    fixture.detectChanges();
    const panel = fixture.debugElement.query(By.directive(PanelCarga)).injector.get(PanelCarga);
    panel.formulario.controls.sociedad.setValue('S1');
    http.expectOne(request => request.url === '/api/shared/personneldivisions')
      .flush({ l: [{ PersonnelDivisionValue: 'D1', PersonnelDivisionName: 'División 1' }] });
    panel.formulario.controls.division.setValue('D1');
    panel.formulario.controls.tercerFiltro.setValue('P1');
    fixture.detectChanges();
    return { fixture, http, panel };
  }

  it.each(['sociedad', 'division', 'tercerFiltro'] as const)(
    'muestra el aviso sin consultar cuando falta %s y lo retira al reintentar con filtros completos',
    (control) => {
      const { fixture, http, panel } = prepararPantalla();
      const button: HTMLButtonElement = fixture.nativeElement.querySelector('button.action-button');
      expect(button.disabled).toBe(false);
      expect(fixture.nativeElement.querySelector('.aviso-filtros')).toBeNull();
      const valor = panel.formulario.controls[control].value;
      panel.formulario.controls[control].setValue(null);
      button.click();
      fixture.detectChanges();

      expect(fixture.nativeElement.querySelector('.aviso-filtros[role=alert]').textContent)
        .toContain('Por favor seleccione Periodo, Sociedad y División de Personal.');
      expect(fixture.nativeElement.querySelector('.resultado-carga--error')).toBeNull();
      expect(fixture.componentInstance.cargando()).toBe(false);
      http.expectNone(endpoint);
      const estados: HTMLElement = fixture.nativeElement.querySelector('.estados-lotes');
      expect(estados.nextElementSibling?.classList.contains('aviso-filtros')).toBe(true);

      panel.formulario.controls[control].setValue(valor);
      if (control === 'sociedad') {
        http.expectOne(request => request.url === '/api/shared/personneldivisions')
          .flush({ l: [{ PersonnelDivisionValue: 'D1', PersonnelDivisionName: 'División 1' }] });
        panel.formulario.controls.division.setValue('D1');
      }
      button.click();
      fixture.detectChanges();
      expect(fixture.nativeElement.querySelector('.aviso-filtros')).toBeNull();
      const consulta = http.expectOne(endpoint);
      expect(consulta.request.body).toEqual({ Period: 'P1', Society: 'S1', PersonnelDivision: 'D1' });
      consulta.flush({ d: false });
    },
  );

  it('descarta el resultado anterior al rechazar el valor legado sin selección', () => {
    const { fixture, http, panel } = prepararPantalla();
    fixture.componentInstance.resultadoVisible.set(true);
    fixture.componentInstance.mensaje.set('<p>Resultado anterior</p>');
    panel.formulario.controls.tercerFiltro.setValue(-1);
    fixture.componentInstance.mostrarReporte();
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('.aviso-filtros')).not.toBeNull();
    expect(fixture.componentInstance.resultadoVisible()).toBe(false);
    expect(fixture.componentInstance.mensaje()).toBe('');
    http.expectNone(endpoint);
  });

  it('mantiene los errores HTTP como errores y no como avisos de filtros', () => {
    const { fixture, http } = prepararPantalla();
    fixture.componentInstance.mostrarReporte();
    http.expectOne(endpoint).flush({}, { status: 500, statusText: 'Error' });
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('.aviso-filtros')).toBeNull();
    expect(fixture.nativeElement.querySelector('.resultado-carga--error').textContent)
      .toContain('No se pudo consultar el historial');
  });
});

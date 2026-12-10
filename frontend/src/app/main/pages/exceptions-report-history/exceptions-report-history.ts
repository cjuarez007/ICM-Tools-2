import { afterRenderEffect, Component, computed, DestroyRef, ElementRef, inject, OnInit, signal, ViewChild } from '@angular/core';
import type { Api } from 'datatables.net';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { HttpErrorResponse } from '@angular/common/http';
import { map, of, Subscription, switchMap, finalize } from 'rxjs';
import { SharedService } from '../../../shared/shared.service';
import type { PeriodResponse, PersonnelDivisionResponse } from '../../../shared/shared.models';
import { FileDownloadService } from '../../../shared/file-download/file-download.service';
import { FileDeleteService } from '../../../shared/file-delete/file-delete.service';
import { FormStatusService } from '../../../shared/form-status/form-status.service';
import { SuccessTableService } from '../../../shared/success-table/success-table.service';
import { ExcepcionesConfigurationService } from './exceptions-report-history.service'; 
import { PanelCarga, type PanelCargaOption } from '../../components/panel-carga/panel-carga';

function escaparHtml(valor: string): string {
  return valor.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
}

@Component({
  selector: 'app-exceptions-report-history',
  standalone: false,
  providers: [SharedService, ExcepcionesConfigurationService, FileDownloadService, FileDeleteService, FormStatusService],
  styleUrl: './exceptions-report-history.css',
  templateUrl: './exceptions-report-history.html',
})
export class ExceptionsReportHistory implements OnInit {
  private readonly shared = inject(SharedService);
  private readonly excepciones = inject(ExcepcionesConfigurationService);
  private readonly download = inject(FileDownloadService);
  private readonly tables = inject(SuccessTableService);
  private readonly destroyRef = inject(DestroyRef);

  readonly cargando = signal(false);
  readonly formStatus = inject(FormStatusService);
  // El aviso de procesamiento se muestra desde esta página (debajo de los estados); el panel solo recibe el estado sin 'processing'.
  readonly estadoPanel = computed(() => this.formStatus.status() === 'processing' ? 'newfile' : this.formStatus.status());
  readonly mensaje = signal('');
  readonly avisoFiltros = signal('');
  readonly resultadoVisible = signal(false);
  readonly modalVisible = signal(false);
  readonly modalTitulo = signal('');
  readonly modalCabecera = signal('');
  readonly modalContenido = signal('');
  @ViewChild(PanelCarga) set panelCarga(panel: PanelCarga | undefined) {
    this.formStatus.setFormTarget(panel);
  }
  readonly archivoResultado = signal('');
  protected sociedad: string | number | null = null;
  protected division: string | number | null = null;
  protected periodo: string | number | null = null;
  readonly periodos = signal<PanelCargaOption[]>([]);
  readonly divisiones = signal<PanelCargaOption[]>([]);
  readonly errorDivisiones = signal('');
  readonly errorPeriodos = signal('');
  private consultaDivisiones?: Subscription;
  private consultaPeriodos?: Subscription;
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);
  /** Filtros con los que se obtuvo el historial visible; el detalle usa estos y no los selectores actuales. */
  private consulta = { periodo: '', sociedad: '', division: '' };
  private pulsoEnFondo = false;

  constructor() {
    afterRenderEffect((onCleanup) => {
      if (!this.resultadoVisible() || !this.mensaje()) return;
      const tabla = this.host.nativeElement.querySelector<HTMLTableElement>('.resultado-carga__contenido table');
      if (!tabla) return;
      let activa = true;
      let api: Api | undefined;
      onCleanup(() => {
        activa = false;
        api?.destroy();
      });
      void this.tables.activateSuccess(tabla).then(resultado => { if (activa) api = resultado; else resultado.destroy(); });
    });

    afterRenderEffect((onCleanup) => {
      if (!this.modalVisible() || !this.modalContenido()) return;
      const tabla = this.host.nativeElement.querySelector<HTMLTableElement>('.detalle-lote__contenido table');
      if (!tabla) return;
      let activa = true;
      let api: Api | undefined;
      onCleanup(() => {
        activa = false;
        api?.destroy();
      });
      void this.paginarDetalle(tabla).then(resultado => { if (activa) api = resultado; else resultado.destroy(); });
    });
  }

  ngOnInit(): void {
    this.cargarPeriodos();
  }

  /** La tabla del detalle solo se pagina: sin buscador, sin exportar ni copiar (a diferencia de activateSuccess). */
  private async paginarDetalle(tabla: HTMLTableElement): Promise<Api> {
    const { default: DataTable } = await import('datatables.net-dt');
    if (DataTable.isDataTable(tabla)) {
      new DataTable.Api(tabla).destroy();
    }
    return new DataTable(tabla, {
      searching: false,
      lengthChange: false,
      pageLength: 10,
      dom: 'rt<"detalle-lote__pie"ip>',
      language: {
        emptyTable: 'No hay información disponible',
        info: 'Mostrando de _START_ a _END_ de _TOTAL_ registros',
        infoEmpty: 'Mostrando 0 a 0 de 0 registros',
        paginate: { first: 'Primera', last: 'Última', next: 'Siguiente', previous: 'Anterior' },
      },
    });
  }

  cargarPeriodos(): void {
    type PeriodoCrudo = { periodId: string; periodName: string };
    this.consultaPeriodos?.unsubscribe();
    this.periodos.set([]);
    this.errorPeriodos.set('');
    this.consultaPeriodos = this.shared.loadPeriods("femcoepqa")
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (respuesta: PeriodResponse | PeriodoCrudo[] | null) => {
          const lista = respuesta == null ? [] : Array.isArray(respuesta) ? respuesta : respuesta.l;
          this.periodos.set(lista.map(p => 'periodId' in p
            ? { value: p.periodId, label: p.periodName }
            : { value: p.value, label: p.label }));
        },
        error: () => this.errorPeriodos.set('No se pudieron cargar los periodos.'),
      });
  }

  cambiarSociedad(sociedad: string | number | null, panel: PanelCarga): void {
    type DivisionCruda = { personalDivision: string | number; description: string };

    this.consultaDivisiones?.unsubscribe();
    this.sociedad = sociedad;
    panel.formulario.controls.division.reset(null);
    this.divisiones.set([]);
    this.errorDivisiones.set('');
    if (sociedad == null || sociedad === '') return;
    this.consultaDivisiones = this.shared.loadPersonnelDivisions(String(sociedad))
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (respuesta: PersonnelDivisionResponse | DivisionCruda[]) => {
          const lista = Array.isArray(respuesta) ? respuesta : respuesta.l;
          this.divisiones.set(lista.map(d => 'personalDivision' in d
            ? { value: d.personalDivision, label: d.description }
            : { value: d.PersonnelDivisionValue, label: d.PersonnelDivisionName }));
        },
        error: () => this.errorDivisiones.set('No se pudieron cargar las divisiones.'),
      });
  }

  limpiarResultado(): void {
    this.avisoFiltros.set('');
    this.archivoResultado.set('');
    this.formStatus.setFormStatus('newfile');
    this.ocultarResultado();
  }

  private ocultarResultado(): void {
    this.resultadoVisible.set(false);
    this.mensaje.set('');
  }

  /** Actualiza la barra de progreso (equivalente al setLoadingBar del legado). */
  private setLoadingBar(estado: string, progress: number): void {
    this.formStatus.setLoadingBar(estado, progress);
  }

  mostrarReporte(): void {
    if (this.cargando()) return;

    const periodo = this.periodo == null ? '' : String(this.periodo).trim();
    const sociedad = this.sociedad == null ? '' : String(this.sociedad).trim();
    const division = this.division == null ? '' : String(this.division).trim();
    this.ocultarResultado();
    this.avisoFiltros.set('');
    if (!periodo || periodo === '-1' || !sociedad || sociedad === '-1' || !division || division === '-1') {
      this.formStatus.setFormStatus('newfile');
      this.avisoFiltros.set('Por favor seleccione Periodo, Sociedad y División de Personal.');
      return;
    }

    this.cargando.set(true);
    this.formStatus.setFormStatus('processing');
    this.excepciones.historialCargas({ Period: periodo, Society: sociedad, PersonnelDivision: division })
      .pipe(
        finalize(() => this.cargando.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (respuesta) => {
          this.consulta = { periodo, sociedad, division };
          if (respuesta.d === false) {
            this.mensaje.set(this.encabezadoFiltros(periodo, sociedad, division));
          } else {
            this.mensaje.set(this.encabezadoFiltros(periodo, sociedad, division) + respuesta.d);
          }
          this.resultadoVisible.set(true);
          this.formStatus.setFormStatus('success');
          this.formStatus.setFormStatus('newfile');
        },
        error: (error: HttpErrorResponse) => {
          this.mostrarError(error.status === 401
            ? 'La sesión expiró. Inicie sesión nuevamente.'
            : 'No se pudo consultar el historial de cargas de Excepciones.');
        },
      });
  }

  /** Equivalente a getDetails del legado: consulta el detalle de un lote y lo muestra en el modal. */
  verDetalle(lote: number | string, sociedad: string, division: string, periodo: string): void {
    this.modalTitulo.set(`Excepciones lote #${escaparHtml(String(lote))}`);
    this.modalCabecera.set(`<strong>Sociedad:</strong> ${escaparHtml(sociedad)}`
      + `&nbsp;&nbsp;&nbsp;<strong>División de Personal:</strong> ${escaparHtml(division)}`
      + `&nbsp;&nbsp;&nbsp;<strong>Periodo:</strong> ${escaparHtml(periodo)}<br/>`);
    this.modalContenido.set('');
    this.modalVisible.set(true);
    this.excepciones.detalleHistorial({ LotData: String(lote) })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (respuesta) => this.modalContenido.set(respuesta.d === false ? '' : respuesta.d),
        error: (error: HttpErrorResponse) => this.modalContenido.set(
          `<p role="alert">${escaparHtml(error.status === 401
            ? 'La sesión expiró. Inicie sesión nuevamente.'
            : 'No se pudo consultar el detalle del lote.')}</p>`),
      });
  }

  cerrarDetalle(): void {
    this.modalVisible.set(false);
    this.modalContenido.set('');
  }

  /** Abre el detalle al pulsar el botón de ojo de una fila del historial (la columna Lote es la primera). */
  onClickResultado(evento: MouseEvent): void {
    const boton = (evento.target as Element).closest('.btn-ver-detalle');
    const lote = boton?.closest('tr')?.querySelector('td')?.textContent?.trim();
    if (!lote) return;
    this.verDetalle(lote, this.consulta.sociedad, this.consulta.division, this.consulta.periodo);
  }

  /** Cierra el modal solo si el clic empezó y terminó en el fondo; evita cerrarlo al interactuar con la tabla. */
  onPresionarFondoModal(evento: MouseEvent): void {
    this.pulsoEnFondo = evento.target === evento.currentTarget;
  }

  onClickFondoModal(evento: MouseEvent): void {
    const cerrar = this.pulsoEnFondo && evento.target === evento.currentTarget;
    this.pulsoEnFondo = false;
    if (cerrar) this.cerrarDetalle();
  }

  private encabezadoFiltros(periodo: string, sociedad: string, division: string): string {
    return `<div class="filtros-reporte"><strong>Filtros:</strong>`
      + `<span class="filtros-reporte__etiqueta">Periodo <span class="filtros-reporte__valor">${escaparHtml(periodo)}</span></span>`
      + `<span class="filtros-reporte__etiqueta">Sociedad <span class="filtros-reporte__valor">${escaparHtml(sociedad)}</span></span>`
      + `<span class="filtros-reporte__etiqueta">División de Personal <span class="filtros-reporte__valor">${escaparHtml(division)}</span></span>`
      + `</div>`;
  }

  private mostrarError(message: string): void {
    this.ocultarResultado();
    this.formStatus.setFormStatus('error');
    this.formStatus.setErrorMessage(message);
  }

}

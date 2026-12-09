import { afterRenderEffect, Component, DestroyRef, ElementRef, inject, OnInit, signal, ViewChild } from '@angular/core';
import type { Api } from 'datatables.net';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { HttpErrorResponse } from '@angular/common/http';
import { finalize, Subscription } from 'rxjs';
import { SharedService } from '../../../shared/shared.service';
import type { PeriodResponse, PersonnelDivisionResponse } from '../../../shared/shared.models';
import { FileDownloadService } from '../../../shared/file-download/file-download.service';
import { FileDeleteService } from '../../../shared/file-delete/file-delete.service';
import { FormStatusService } from '../../../shared/form-status/form-status.service';
import { SuccessTableService } from '../../../shared/success-table/success-table.service';
import { ExcepcionesConfigurationService } from './exceptions-configuration.service';
import { PanelCarga, type PanelCargaOption } from '../../components/panel-carga/panel-carga';

@Component({
  selector: 'app-exceptions-configuration',
  standalone: false,
  providers: [SharedService, ExcepcionesConfigurationService, FileDownloadService, FileDeleteService, FormStatusService],
  styleUrl: './exceptions-configuration.css',
  templateUrl: './exceptions-configuration.html',
})
export class ExceptionsConfiguration implements OnInit {
  private readonly shared = inject(SharedService);
  private readonly excepciones = inject(ExcepcionesConfigurationService);
  private readonly download = inject(FileDownloadService);
  private readonly tables = inject(SuccessTableService);
  private readonly destroyRef = inject(DestroyRef);

  readonly cargando = signal(false);
  readonly formStatus = inject(FormStatusService);
  readonly mensaje = signal('');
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

  constructor() {
    afterRenderEffect((onCleanup) => {
      const estado = this.formStatus.status();
      if (estado !== 'error' && estado !== 'success' && estado !== 'partial') return;
      const tabla = this.host.nativeElement.querySelector<HTMLTableElement>('.resultado-carga__contenido table');
      if (!tabla) return;
      let activa = true;
      let api: Api | undefined;
      onCleanup(() => {
        activa = false;
        api?.destroy();
      });
      const resultado = estado !== 'error'
        ? this.tables.activateSuccess(tabla)
        : this.tables.activateTable(tabla);
      void resultado
        .then(resultado => {
          if (!activa) {
            resultado.destroy();
            return;
          }
          api = resultado;
          if (estado === 'success') {
            api.columns([0, 1]).visible(false);
            api.columns.adjust().responsive.recalc();
          }
        })
        .catch((error: unknown) => {
          console.error('Error preparando la tabla de configuración de Excepciones:', error);
          if (activa) this.mostrarError('No se pudo preparar la tabla de configuración de Excepciones.');
        });
    });
  }

  ngOnInit(): void {
    this.cargarPeriodos();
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
    this.archivoResultado.set('');
    this.formStatus.setFormStatus('newfile');
    this.mensaje.set('');
  }

  mostrarReporte(): void {
    if (this.cargando()) return;

    const sociedad = this.sociedad == null ? '' : String(this.sociedad).trim();
    const division = this.division == null ? '' : String(this.division).trim();
    this.mensaje.set('');
    if (!sociedad || sociedad === '-1' || !division || division === '-1') {
      this.mostrarError('Por favor seleccione Sociedad y División de Personal.');
      return;
    }

    this.cargando.set(true);
    this.formStatus.setFormStatus('processing');
    this.excepciones.listarConfiguracion({ Society: sociedad, PersonnelDivision: division })
      .pipe(
        finalize(() => this.cargando.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (respuesta) => {
          if (respuesta.d === false) {
            this.mostrarError('No existe configuración de Excepciones para la Sociedad y División de Personal seleccionadas.');
            this.formStatus.setErrorDetail(`Sociedad ${sociedad}, División de Personal ${division}.`);
          } else if (respuesta.d === true && typeof respuesta.r === 'string' && respuesta.r.trim()) {
            this.mensaje.set(this.encabezadoFiltros(sociedad, division) + respuesta.r);
            this.formStatus.setFormStatus('success');
          } else {
            this.mostrarError('La respuesta de configuración de Excepciones no contiene una tabla válida.');
          }
        },
        error: (error: HttpErrorResponse) => {
          this.mostrarError(error.status === 401
            ? 'La sesión expiró. Inicie sesión nuevamente.'
            : 'No se pudo consultar la configuración de Excepciones.');
          const detalle: unknown = error.error;
          if (typeof detalle === 'string') {
            this.formStatus.setErrorDetail(detalle);
          } else if (detalle !== null && typeof detalle === 'object'
              && 'error' in detalle && typeof detalle.error === 'string') {
            this.formStatus.setErrorDetail(detalle.error);
          }
        },
      });
  }

  private encabezadoFiltros(sociedad: string, division: string): string {
    const escapar = (valor: string) => valor.replace(/&/g, '&amp;')
      .replace(/</g, '&lt;').replace(/>/g, '&gt;');
    return `<div class="filtros-reporte"><strong>Filtros:</strong>`
      + `<span class="filtros-reporte__etiqueta">Sociedad <span class="filtros-reporte__valor">${escapar(sociedad)}</span></span>`
      + `<span class="filtros-reporte__etiqueta">División de Personal <span class="filtros-reporte__valor">${escapar(division)}</span></span>`
      + `</div>`;
  }

  private mostrarError(message: string): void {
    this.formStatus.setFormStatus('error');
    this.formStatus.setErrorMessage(message);
    this.formStatus.setErrorDetail('');
  }

  async descargarResultado(): Promise<void> {
    try {
      await this.download.downloadAndDeleteFile(this.archivoResultado());
      this.archivoResultado.set('');
    } catch {
      this.mostrarError('No se pudo descargar el archivo de registros inválidos.');
    }
  }

}

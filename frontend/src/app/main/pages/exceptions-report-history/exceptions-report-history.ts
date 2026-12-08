import { afterRenderEffect, Component, DestroyRef, ElementRef, inject, OnInit, signal, ViewChild } from '@angular/core';
import type { Api } from 'datatables.net';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { HttpErrorResponse } from '@angular/common/http';
import { map, of, Subscription, switchMap } from 'rxjs';
import { SharedService } from '../../../shared/shared.service';
import type { PeriodResponse, PersonnelDivisionResponse } from '../../../shared/shared.models';
import { FileDownloadService } from '../../../shared/file-download/file-download.service';
import { FileDeleteService } from '../../../shared/file-delete/file-delete.service';
import { FormStatusService } from '../../../shared/form-status/form-status.service';
import { SuccessTableService } from '../../../shared/success-table/success-table.service';
import { ExcepcionesConfigurationService } from './exceptions-report-history.service'; 
import { PanelCarga, type PanelCargaOption } from '../../components/panel-carga/panel-carga';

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
      void resultado.then(resultado => { if (activa) api = resultado; else resultado.destroy(); });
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

  /** Actualiza la barra de progreso (equivalente al setLoadingBar del legado). */
  private setLoadingBar(estado: string, progress: number): void {
    this.formStatus.setLoadingBar(estado, progress);
  }

  subirArchivo(archivo: File): void {
    if (this.cargando()) {
      return;
    }

    let porcentaje = 0;
    let mensaje = '';

    this.cargando.set(true);
    this.limpiarResultado();
    this.formStatus.setFormStatus('processing');
    porcentaje = 10;
    mensaje = 'Verificando archivo...';
    this.setLoadingBar(mensaje, porcentaje);
    const extension = archivo.name.substring(archivo.name.lastIndexOf('.')).toLowerCase();
    const file = { FileType: 'Excepciones', Extension: extension };
    const importRequest = {
      ...file,
      Society: this.sociedad == null ? '' : String(this.sociedad),
      PersonnelDivision: this.division == null ? '' : String(this.division),
      Period: this.periodo == null ? '' : String(this.periodo),
    };
    let importacionEnviada = false;
    this.excepciones.uploadFile(archivo)
      .pipe(
        switchMap((respuesta) => {
          if (respuesta.d === true) {
            porcentaje = 20;
            mensaje = 'Iniciando importación...';
            this.setLoadingBar(mensaje, porcentaje);
            return this.shared.checkFileExists(file);
          }
          return of(respuesta);
        }),
        switchMap((respuesta) => {
          if (respuesta.d === true) {
            porcentaje = 25;
            mensaje = 'Validando formato de Excel';
            this.setLoadingBar(mensaje, porcentaje);
            return this.shared.validateExcel({
              ...file,
              columns: ['Empleado', 'Fecha', 'CCNom', 'Monto', 'Motivo'],
              types: ['String', 'String', 'String', 'Decimal', 'String'],
              nulleable_columns: [],
              LogPage: 'Excepciones',
              LogType: 'Validar',
              LogBody: '',
            });
          }

          return of(respuesta);
        }),
        switchMap((respuesta) => {
          if (respuesta.d !== true) {
            return of({ tipo: 'validacion' as const, respuesta });
          }
          porcentaje = 50;
          mensaje = 'Preparando registros para iniciar validación...';
          this.setLoadingBar(mensaje, porcentaje);
          importacionEnviada = true;
          return this.excepciones.importar(importRequest).pipe(
            switchMap((importacion) => {
              if (importacion.d !== true && importacion.d !== 1 && importacion.d !== 2) {
                return of({ tipo: 'importacion' as const, respuesta: importacion });
              }
              porcentaje = 75;
              mensaje = 'Validando Excepciones en ICM...';
              this.setLoadingBar(mensaje, porcentaje);
              return this.excepciones.validarInfoIcm(importRequest).pipe(
                switchMap((validacion) => {
                  if (validacion.d !== true) {
                    return of({ tipo: 'rechazo' as const, respuesta: validacion });
                  }
                  porcentaje = 90;
                  mensaje = 'Insertando Excepciones';
                  this.setLoadingBar(mensaje, porcentaje);
                  return this.excepciones.insertarExcepciones(importRequest).pipe(
                    switchMap((insercion) => {
                      if (insercion.d !== true) {
                        return of({ tipo: 'rechazo' as const, respuesta: { d: false, r: 'No se pudieron insertar los registros.' } });
                      }
                      porcentaje = 95;
                      mensaje = 'Finalizando confirmaciones';
                      this.setLoadingBar(mensaje, porcentaje);
                      return this.excepciones.confirmarExcepciones(importRequest).pipe(
                        map((confirmacion) => (confirmacion.d === true
                          ? { tipo: 'importacion' as const, respuesta: importacion }
                          : { tipo: 'rechazo' as const, respuesta: { d: false, r: confirmacion.r || 'No se pudo confirmar la importación.' } })),
                      );
                    }),
                  );
                }),
              );
            }),
          );
        }),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: ({ tipo, respuesta }) => {
          this.cargando.set(false);
          if (tipo === 'validacion') {
            const resumen = 'm' in respuesta && typeof respuesta.m === 'string' && respuesta.m
              ? respuesta.m : 'Por favor ajuste el archivo de acuerdo a los problemas detectados y vuelva a intentar la carga.<br>';
            this.mostrarError(typeof respuesta.d === 'string' ? `${resumen}<br>${respuesta.d}` : resumen);
            return;
          }
          if (tipo === 'rechazo') {
            this.setLoadingBar(mensaje, porcentaje);
            this.mostrarError(respuesta.r || 'Se encontraron registros inválidos.');
            return;
          }
          this.archivoResultado.set(respuesta.f || '');

          if (respuesta.d === true || respuesta.d === 1 || respuesta.d === 2) {
            porcentaje = 100;
            this.setLoadingBar(respuesta.d === 2 ? '¡Carga completada!' : '¡Completado!', porcentaje);
            this.mensaje.set(respuesta.r || (respuesta.d === 2
              ? 'La importación se completó exitosamente.'
              : 'La carga fue realizada con exito, para seguimiento del lote puede revisar el <a href="../Pages/ExceptionsReportHistory.aspx">reporte de historial de cargas</a>'));
            this.formStatus.setFormStatus(respuesta.d === 2 ? 'partial' : 'success');
            return;
          }
          this.setLoadingBar(mensaje, porcentaje);
          this.mostrarError(respuesta.r || respuesta.m || 'No se importaron registros.');
        },
        error: (error: unknown) => {
          this.cargando.set(false);
          let message: string;
          if (error instanceof HttpErrorResponse && error.status === 401) {
            message = 'La sesión no está autenticada. Inicia sesión antes de importar.';
          } else if (importacionEnviada) {
            message = 'No se pudo confirmar el resultado de la importación. Verifica los datos antes de reintentar.';
          } else {
            message = 'No se pudo subir o validar el archivo. Verifica que el backend esté disponible.';
          }
          this.mostrarError(message);
        },
      });
  }

  mostrarReporte(): void {
    // this.limpiarResultado();
    alert('Mostrar reporte');
    // Pendiente: llamar al endpoint del reporte y mostrar la tabla de resultados.
  }

  private mostrarError(message: string): void {
    this.formStatus.setFormStatus('error');
    this.formStatus.setErrorMessage(message);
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

import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectorRef, Component, DestroyRef, ElementRef, Renderer2, ViewChild, inject } from '@angular/core';
import type { Api } from 'datatables.net';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Router } from '@angular/router';
import { finalize, Subscription } from 'rxjs';
import { ExcelValidationService } from '../../../shared/excel-validation/excel-validation.service';
import { FileCheckService } from '../../../shared/file-check/file-check.service';
import { FormStatusService } from '../../../shared/form-status/form-status.service';
import { FileDeleteService } from '../../../shared/file-delete/file-delete.service';
import { FileDownloadService } from '../../../shared/file-download/file-download.service';
import { SharedService } from '../../../shared/shared.service';
import { SuccessTableService } from '../../../shared/success-table/success-table.service';
import { PanelCargaBonosTransporte } from '../../components/panel-carga-bonos-transporte/panel-carga-bonos-transporte';
import { PanelCargaOption } from '../../components/panel-carga/panel-carga';
import { BonosTransporteService } from './bonos-transporte.service';

@Component({
  selector: 'app-bonos-transporte',
  standalone: false,
  styleUrl: './bonos-transporte.css',
  templateUrl: './bonos-transporte.html',
  providers: [
    BonosTransporteService, FileCheckService, ExcelValidationService, FormStatusService,
    FileDeleteService, FileDownloadService,
  ],
})
export class BonosTransporte {
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly renderer = inject(Renderer2);
  private readonly destroyRef = inject(DestroyRef);
  private readonly fileCheck = inject(FileCheckService);
  private readonly bonosTransporte = inject(BonosTransporteService);
  private readonly tables = inject(SuccessTableService);
  private readonly changeDetector = inject(ChangeDetectorRef);
  private readonly download = inject(FileDownloadService);
  private readonly shared = inject(SharedService);
  private readonly router = inject(Router);
  private tableApi?: Api;
  private divisionesSubscription?: Subscription;
  private uploadedFile: File | null = null;
  readonly formStatus = inject(FormStatusService);

  constructor() {
    this.destroyRef.onDestroy(() => this.tableApi?.destroy());
  }

  @ViewChild(PanelCargaBonosTransporte) set panelCarga(panel: PanelCargaBonosTransporte | undefined) {
    this.formStatus.setFormTarget(panel);
  }

  readonly pageConfig = {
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
  };

  readonly etiquetaSociedad = 'Sociedad';
  readonly etiquetaDivision = 'División de Personal';
  readonly etiquetaArchivo = 'Archivo de Bonos de Transporte';
  readonly etiquetaTercerFiltro = 'Periodo';
  sociedades: PanelCargaOption[] = [];
  sociedadesCargando = true;
  errorSociedades = '';
  tercerFiltroOpciones: PanelCargaOption[] = [];
  periodosCargando = true;
  errorPeriodos = '';
  divisiones: PanelCargaOption[] = [];
  divisionesCargando = false;
  errorDivisiones = '';
  divisionesSeleccionadas: string[] | null = null;
  mensajeCarga = '';
  lote: number | null = null;
  cargandoArchivo = false;
  errorSeleccionArchivo = false;
  accesoPermitido = false;
  mensajeAcceso = '';

  ngOnInit(): void {
    this.bonosTransporte.checkAccess()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (response) => {
          if (!response || typeof response.model !== 'string' || !response.model.trim()) {
            this.mensajeAcceso = 'No se pudo obtener el modelo de la sesión.';
            this.changeDetector.markForCheck();
            return;
          }
          this.accesoPermitido = true;
          this.cargarCatalogos(response.model);
          this.changeDetector.markForCheck();
        },
        error: (error: HttpErrorResponse) => {
          if (error.status === 401) {
            void this.router.navigateByUrl('/login');
          } else {
            this.mensajeAcceso = 'No se pudo verificar el acceso a Bonos de Transporte. Intente nuevamente.';
          }
          this.changeDetector.markForCheck();
        },
      });
  }

  private cargarCatalogos(model: string): void {
    this.bonosTransporte.getSocieties()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (sociedades) => {
          this.sociedades = sociedades.map(({ IDSociety, Description }) => ({
            value: IDSociety,
            label: Description,
          }));
          this.sociedadesCargando = false;
          this.changeDetector.markForCheck();
        },
        error: (error: unknown) => {
          console.error('Error al cargar las sociedades de Bonos de Transporte:', error);
          this.sociedadesCargando = false;
          this.errorSociedades = 'No se pudieron cargar las sociedades. Intente nuevamente más tarde.';
          this.changeDetector.markForCheck();
        },
      });
    this.shared.loadPeriods(model)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (periods) => {
          this.tercerFiltroOpciones = periods.map((period) => ({
            value: period.periodId,
            label: period.periodName,
          }));
          this.periodosCargando = false;
          this.changeDetector.markForCheck();
        },
        error: (error: unknown) => {
          console.error('Error al cargar los periodos de Bonos de Transporte:', error);
          this.periodosCargando = false;
          this.errorPeriodos = 'No se pudieron cargar los periodos. Intente nuevamente más tarde.';
          this.changeDetector.markForCheck();
        },
      });
  }

  actualizarSociedad(value: string | number | null): void {
    this.pageConfig.Society = value == null ? '' : String(value);
    this.divisionesSubscription?.unsubscribe();
    this.divisionesSeleccionadas = null;
    this.divisiones = [];
    this.divisionesCargando = false;
    this.errorDivisiones = '';
    this.mensajeCarga = '';
    if (!this.pageConfig.Society || this.pageConfig.Society === '-1') {
      return;
    }

    this.divisionesCargando = true;
    this.divisionesSubscription = this.bonosTransporte.getPersonnelDivisions(this.pageConfig.Society)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (divisiones) => {
          const opciones = divisiones.map(({ personalDivision, description }) => ({
            value: personalDivision,
            label: description,
          }));
          this.divisiones = opciones.length ? [{ value: '!', label: 'Todas' }, ...opciones] : [];
          this.divisionesCargando = false;
          this.changeDetector.markForCheck();
        },
        error: (error: unknown) => {
          console.error('Error al cargar las divisiones de Bonos de Transporte:', error);
          this.divisionesCargando = false;
          this.errorDivisiones = 'No se pudieron cargar las divisiones. Intente nuevamente más tarde.';
          this.changeDetector.markForCheck();
        },
      });
  }

  actualizarDivisiones(values: (string | number)[] | null): void {
    this.divisionesSeleccionadas = values?.map(String) ?? null;
  }

  actualizarPeriodo(value: string | number | null): void {
    this.pageConfig.Period = value == null ? '' : String(value);
  }

  manejarArchivoInvalido(mensaje: string | null): void {
    this.uploadedFile = null;
    this.lote = null;
    if (mensaje) {
      this.errorSeleccionArchivo = true;
      this.mensajeCarga = '';
      this.formStatus.setFormStatus('error');
      this.formStatus.setErrorMessage(mensaje);
      this.formStatus.setErrorDetail('');
    } else if (this.errorSeleccionArchivo) {
      this.errorSeleccionArchivo = false;
      this.formStatus.setFormStatus('newfile');
    }
  }

  subirArchivo(archivo: File): void {
    this.uploadedFile = null;
    this.lote = null;
    this.errorSeleccionArchivo = false;
    this.mensajeCarga = '';
    this.cargandoArchivo = true;
    if (this.formStatus.status() && this.formStatus.status() !== 'processing') {
      this.formStatus.setFormStatus('newfile');
    }
    this.bonosTransporte.uploadFile(archivo)
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => {
          this.cargandoArchivo = false;
          this.changeDetector.markForCheck();
        }),
      )
      .subscribe({
        next: (response) => {
          if (response.d === true) {
            this.uploadedFile = archivo;
            this.pageConfig.Extension = archivo.name.slice(archivo.name.lastIndexOf('.')).toLowerCase();
          } else {
            this.mensajeCarga = response.r || 'No se pudo completar la carga del archivo. Intente nuevamente.';
          }
          this.changeDetector.markForCheck();
        },
        error: (error: HttpErrorResponse) => {
          if (error.status === 401) {
            this.mensajeCarga = 'Debe iniciar sesión para cargar el archivo.';
            void this.router.navigateByUrl('/login');
          } else {
            this.mensajeCarga = 'No se pudo completar la carga del archivo. Intente nuevamente.';
          }
          this.changeDetector.markForCheck();
        },
      });
  }

  startImport(archivo: File): void {
    if (this.divisionesCargando || this.errorDivisiones) {
      this.mensajeCarga = this.divisionesCargando
        ? 'Espere a que se carguen las divisiones de personal.'
        : this.errorDivisiones;
      return;
    }
    const { Society, Period } = this.pageConfig;
    const divisiones = this.divisionesSeleccionadas;
    if (Society && Society !== '-1' && divisiones === null) {
      this.mensajeCarga = `No existen jerarquias para la Sociedad ${Society}`;
      return;
    }
    if (!Period || Period === '-1' || !Society || Society === '-1' || !divisiones?.length) {
      this.mensajeCarga = 'Seleccione filtros y archivo para la carga.';
      return;
    }
    if (this.cargandoArchivo || archivo !== this.uploadedFile) {
      this.mensajeCarga = 'Debe cargar correctamente el archivo antes de iniciar la importación.';
      return;
    }
    this.mensajeCarga = '';
    this.checkFileExistsE();
  }

  checkFileExistsE(): void {
    this.lote = null;
    this.fileCheck.checkFileExists(this.pageConfig, {
      onSuccess: () => this.insertData(),
      activateTable: () => {
        void this.activarTablaErrores().catch((error: unknown) => {
          console.error('Error al activar la tabla de Bonos de Transporte:', error);
        });
      },
      resetBonosTransporte: () => {
        this.lote = null;
        this.pageConfig.File = '-1';
        this.eliminarTablas();
      },
    })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        error: (error: unknown) => {
          console.error('Error al comprobar o validar el archivo de Bonos de Transporte:', error);
        },
      });
  }

  insertData(): void {
    this.formStatus.setLoadingBar('Preparando registros para iniciar validación', 50);
    this.bonosTransporte.insertData({
      Period: this.pageConfig.Period,
      Society: this.pageConfig.Society,
      PersonnelDivision: this.divisionesSeleccionadas?.join(',') ?? '',
      FileType: this.pageConfig.FileType,
      Extension: this.pageConfig.Extension,
    })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (response) => {
          if (response.lote) {
            this.lote = response.lote;
          }
          if (typeof response.d === 'object' && response.d.Success) {
            this.validateInfo();
          } else {
            this.formStatus.setFormStatus('error');
            this.formStatus.setErrorMessage(typeof response.d === 'string' ? response.d : '');
            this.formStatus.setErrorDetail('');
            void this.activarTablaErrores().catch((error: unknown) => {
              console.error('Error al activar la tabla de Bonos de Transporte:', error);
            });
          }
          this.changeDetector.markForCheck();
        },
        error: (error: HttpErrorResponse) => {
          this.formStatus.setFormStatus('error');
          this.formStatus.setErrorMessage('No se pudo preparar la información para validar la carga.');
          if (error.status === 400 && typeof error.error === 'string' && error.error.includes('LIMIT_EXCEED')) {
            void this.mostrarModalBloqueo().catch((modalError: unknown) => {
              console.error('Error al mostrar el bloqueo de carga:', modalError);
            });
          }
        },
      });
  }

  validateInfo(): void {
    this.formStatus.setLoadingBar('Validando Bonos de Transporte', 70);
    this.bonosTransporte.validateInfo()
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.shared.setCourseFlag(false)),
      )
      .subscribe({
        next: (response) => {
          const result = response.d;
          if (!result.Success) {
            this.formStatus.setFormStatus('error');
            this.formStatus.setErrorMessage('No se pudo validar la información de Bonos de Transporte.');
          } else if (result.HasConflicts) {
            this.eliminarTablas();
            this.formStatus.setFormStatus('error');
            this.formStatus.setErrorMessage(result.Html ?? '');
            this.formStatus.setErrorDetail('');
            void this.activarTablaErrores().catch((error: unknown) => {
              console.error('Error al activar la tabla de Bonos de Transporte:', error);
            });
            if (result.DownloadId) {
              void this.download.downloadAndDeleteFile(result.DownloadId).catch((error: unknown) => {
                console.error('Error al descargar o eliminar el reporte de Bonos de Transporte:', error);
                if (!this.destroyRef.destroyed) {
                  this.formStatus.setErrorDetail('No se pudo descargar o eliminar el reporte de conflictos. Contacte a soporte.');
                }
              });
            }
          } else {
            this.formStatus.setLoadingBar('Importación Completa', 100);
            this.formStatus.setFormStatus('success');
          }
          this.changeDetector.markForCheck();
        },
        error: (error: HttpErrorResponse) => {
          this.formStatus.setFormStatus('error');
          this.formStatus.setErrorMessage('No se pudo validar la información de Bonos de Transporte.');
          if (error.status === 400 && typeof error.error === 'string' && error.error.includes('LIMIT_EXCEED')) {
            void this.mostrarModalBloqueo().catch((modalError: unknown) => {
              console.error('Error al mostrar el bloqueo de carga:', modalError);
            });
          }
        },
      });
  }

  private async mostrarModalBloqueo(): Promise<void> {
    const { default: Swal } = await import('sweetalert2');
    await Swal.fire({
      icon: 'warning',
      title: 'Carga bloqueada',
      html: 'Se ha detectado un problema persistente en la carga.<br />Has alcanzado el límite de intentos permitido (3) para esta división. Para evitar inconsistencias,<strong> la carga ha sido bloqueada para esta Division de Personal</strong>.<br />Por favor, contacta a soporte técnico y <strong>continua con la carga de las siguientes Divisiones de Personal</strong>',
    });
  }

  private async activarTablaErrores(): Promise<void> {
    this.tableApi?.destroy();
    this.tableApi = undefined;
    this.changeDetector.detectChanges();
    const table = this.host.nativeElement.querySelector<HTMLTableElement>('[aria-label="Errores de importación"] table');
    if (table) {
      const api = await this.tables.activateTable(table);
      if (this.destroyRef.destroyed || !table.isConnected) {
        api.destroy();
      } else {
        this.tableApi = api;
      }
    }
  }

  eliminarTablas(): void {
    this.tableApi?.destroy();
    this.tableApi = undefined;
    this.host.nativeElement.querySelectorAll('#Table').forEach((table) => {
      this.renderer.removeChild(table.parentNode, table);
    });
  }
}

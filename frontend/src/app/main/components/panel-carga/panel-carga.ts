import {
  Component,
  ChangeDetectorRef,
  ElementRef,
  EventEmitter,
  inject,
  Input,
  OnChanges,
  OnDestroy,
  OnInit,
  Output,
  SimpleChanges,
  ViewChild,
} from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import {
  AbstractControl,
  FormBuilder,
  FormControl,
  FormGroup,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { NavigationEnd, Router } from '@angular/router';
import { filter, Subscription } from 'rxjs';
import { FormStatus } from '../../../shared/shared.models';
import { SharedService } from '../../../shared/shared.service';
import { LoadingBar } from '../../../shared/loading-bar/loading-bar';

export interface PanelCargaOption {
  value: string | number;
  label: string;
}

@Component({
  selector: 'component-panel-carga',
  standalone: false,
  styleUrl: './panel-carga.css',
  templateUrl: './panel-carga.html',
})
export class PanelCarga implements OnChanges, OnDestroy, OnInit {
  private readonly shared = inject(SharedService);
  readonly estadoCarga = toSignal(this.shared.formState$, { requireSync: true });

  @Input() sociedades?: PanelCargaOption[];
  @Input() divisiones?: PanelCargaOption[];
  @Input() titulo = 'Seleccione archivo a cargar';
  @Input() etiquetaImportar = 'Iniciar Importación';
  @Input() cargando = false;
  @Input() estadoProgreso: string | null = null;
  @Input() mostrarEstado = true;
  @Input() soloTodas = false;
  @Input() cargandoArchivo = false;
  @Input() limiteMb = 10;
  @Input() plantilla: string | null = null;
  @Input() etiquetaSociedad = 'Sociedad';
  @Input() etiquetaDivision = 'División de Personal';
  @Input() etiquetaArchivo = 'Archivo';
  @Input() nombreCarga = '';
  @Input() estadoResultado: FormStatus | null = null;
  @Input() mensajeResultado = '';
  @Input() mensajeError = '';
  @Input() detalleError = '';
  @Input() mensajeCarga = '';
  @Input() accesoPermitido = true;
  @Input() mensajeAcceso = '';
  @Input() mostrarProgreso = false;
  @Input() mostrarTercerFiltro = false;
  @Input() etiquetaTercerFiltro = 'Filtro adicional';
  @Input() tercerFiltroOpciones: PanelCargaOption[] = [];
  @ViewChild('archivoInput') private archivoInput?: ElementRef<HTMLInputElement>;

  readonly extensionesPermitidas = ['.csv', '.xlsx'];

  nombreArchivo = 'Ningún archivo seleccionado';
  mensajeArchivo = '';
  archivoValido = false;
  procesando = false;
  importacionDeshabilitada = false;
  etiquetaImportacion: string | null = null;
  sociedadesCargando = false;
  errorSociedades = '';
  sociedadesCargadas: PanelCargaOption[] = [];
  divisionesCargadas: PanelCargaOption[] = [];

  @Output() sociedadChange = new EventEmitter<string | number | null>();
  @Output() divisionChange = new EventEmitter<string | number | null>();
  @Output() tercerFiltroChange = new EventEmitter<string | number | null>();
  @Output() importar = new EventEmitter<File>();
  @Output() archivoChange = new EventEmitter<void>();
  @Output() archivoSeleccionado = new EventEmitter<File>();
  @Output() progresoDisponible = new EventEmitter<LoadingBar | undefined>();

  @ViewChild(LoadingBar) set loadingBar(bar: LoadingBar | undefined) {
    this.progresoDisponible.emit(bar);
  }

  readonly formulario: FormGroup<{
    sociedad: FormControl<string | number | null>;
    division: FormControl<string | number | null>;
    tercerFiltro: FormControl<string | number | null>;
    archivo: FormControl<File | null>;
  }>;

  private readonly plantillasPorRuta: Record<string, string> = {
    BonosTransporte: 'ICMToolsPlantilla_BonosTransporte.xlsx',
    EmpleadosLideres: 'ICMToolsPlantilla_EmpleadosLideres.xlsx',
    Enfoque: 'ICMToolsPlantilla_Enfoque.xlsx',
    ExceptionsUpload: 'ICMToolsPlantilla_Excepciones.xlsx',
    MultiTiendaFijoEntrada: 'ICMToolsPlantilla_MultiTiendaFijoEntrada.xlsx',
    PagosManualesCarga: 'ICMToolsPlantilla_PagosManuales.xlsx',
    TiendasUpload: 'ICMToolsPlantilla_Tiendas.xlsx',
    TiendasGanadoras: 'ICMToolsPlantilla_TiendasGanadoras.xlsx',
    MTTVEntradaEnfoque: 'ICMToolsPlantilla_MTTVEntradaEnfoque.xlsx',
    MTTVEntradaVentas: 'ICMToolsPlantilla_MTTVEntradaVentas.xlsx',
    MTTVEntrada: 'ICMToolsPlantilla_MTTVEntrada.xlsx',
    EmpleadosActivos: 'ICMToolsPlantilla_EmpleadoActivo.xlsx',
    MontoDistribuibleCategoria: 'ICMToolsPlantilla_MontoDistribuible_CCNOM.xlsx',
    VentaMonto: 'ICMToolsPlantilla_VentaMonto_CCNOM.xlsx',
    VentaUnidadesCategoria: 'ICMToolsPlantilla_VentaUnidades_118A.xlsx',
    PorcentajeVenta: 'ICMToolsPlantilla_PorcentajeVenta.xlsx',
    ConfiguracionDistribuciones: 'ICMToolsPlantilla_ConfiguracionDistribuciones.xlsx',
    ConfigSalesPercentageCarga: 'ICMToolsPlantilla_ConfiguracionPorcentajeVentas.xlsx',
    HistEmpleadosActivos: 'ICMToolsPlantilla_HistEmpleadosActivos.xlsx',
    ImportMetas: 'ICMToolsPlantilla_Metas.xlsx',
    ImportVentas: 'ICMToolsPlantilla_Ventas.xlsx',
  };

  private routerSubscription: Subscription;
  private sociedadesSubscription?: Subscription;
  private divisionesSubscription?: Subscription;
  private inicializado = false;
  nombreArchivoPlantilla: string | null = null;

  constructor(
    private readonly router: Router,
    private readonly formBuilder: FormBuilder,
    private readonly changeDetector: ChangeDetectorRef,
  ) {
    this.formulario = this.formBuilder.group({
      sociedad: this.formBuilder.control<string | number | null>(null),
      division: this.formBuilder.control<string | number | null>(null),
      tercerFiltro: this.formBuilder.control<string | number | null>(null),
      archivo: this.formBuilder.control<File | null>(null, [
        Validators.required,
        (control: AbstractControl<File | null>): ValidationErrors | null =>
          this.validarArchivoControl(control),
      ]),
    });

    this.configurarTercerFiltro();

    this.routerSubscription = this.router.events
      .pipe(filter((event): event is NavigationEnd => event instanceof NavigationEnd))
      .subscribe(() => this.actualizarPlantillaPorRuta());

    this.formulario.controls.sociedad.valueChanges.subscribe((value) => {
      if (!this.soloTodas) {
        this.formulario.controls.division.setValue(null);
      }
      this.sociedadChange.emit(value);
      this.cargarDivisiones(value);
    });

    this.formulario.controls.division.valueChanges.subscribe((value) => {
      this.divisionChange.emit(value);
    });

    this.formulario.controls.tercerFiltro.valueChanges.subscribe((value) => {
      this.tercerFiltroChange.emit(value);
    });

    this.actualizarPlantillaPorRuta();
  }

  ngOnInit(): void {
    this.inicializado = true;
    this.actualizarSociedades();
  }

  ngOnChanges(changes: SimpleChanges): void {
    if (changes['divisiones'] || changes['accesoPermitido']) {
      this.cargarDivisiones(this.formulario.controls.sociedad.value);
    }
    if (changes['soloTodas']) {
      this.formulario.patchValue({
        sociedad: this.soloTodas ? -1 : null,
        division: this.soloTodas ? -1 : null,
      });
    }

    if (changes['plantilla']) {
      this.actualizarPlantillaPorRuta();
    }

    if (this.inicializado && (changes['soloTodas'] || changes['sociedades'] || changes['accesoPermitido'])) {
      this.actualizarSociedades();
    }

    if (
      changes['mostrarTercerFiltro'] ||
      changes['etiquetaTercerFiltro'] ||
      changes['tercerFiltroOpciones']
    ) {
      this.configurarTercerFiltro();
    }
  }

  ngOnDestroy(): void {
    this.routerSubscription.unsubscribe();
    this.sociedadesSubscription?.unsubscribe();
    this.divisionesSubscription?.unsubscribe();
  }

  private cargarDivisiones(sociedad: string | number | null): void {
    this.divisionesSubscription?.unsubscribe();
    this.divisionesCargadas = [];
    if (!this.accesoPermitido || this.soloTodas || this.divisiones !== undefined || sociedad === null || sociedad === '') {
      return;
    }
    this.divisionesSubscription = this.shared.loadPersonnelDivisions(String(sociedad)).subscribe({
      next: (opciones) => {
        this.divisionesCargadas = opciones.map(({ personalDivision, description }) =>
          ({ value: personalDivision, label: description }));
        this.changeDetector.markForCheck();
      },
      error: () => this.changeDetector.markForCheck(),
    });
  }

  private actualizarSociedades(): void {
    this.sociedadesSubscription?.unsubscribe();
    this.sociedadesCargando = false;
    this.errorSociedades = '';
    this.sociedadesCargadas = [];
    if (!this.accesoPermitido || this.soloTodas || this.sociedades !== undefined) {
      this.actualizarEstadoSociedad();
      return;
    }
    this.sociedadesCargando = true;
    this.actualizarEstadoSociedad();
    this.sociedadesSubscription = this.shared.loadSocieties().subscribe({
      next: (sociedades) => {
        this.sociedadesCargadas = sociedades.map(({ value, text }) => ({ value, label: text }));
        this.sociedadesCargando = false;
        this.actualizarEstadoSociedad();
        this.changeDetector.markForCheck();
      },
      error: (error: unknown) => {
        console.error('Error cargando sociedades:', error);
        this.sociedadesCargando = false;
        this.errorSociedades = 'No se pudieron cargar las sociedades.';
        this.actualizarEstadoSociedad();
        this.changeDetector.markForCheck();
      },
    });
  }

  private actualizarEstadoSociedad(): void {
    const sociedad = this.formulario.controls.sociedad;
    if (this.procesando || this.sociedadesCargando || this.errorSociedades) {
      sociedad.disable({ emitEvent: false });
    } else {
      sociedad.enable({ emitEvent: false });
    }
  }

  private actualizarPlantillaPorRuta(): void {
    const rutaActual = this.router.url.split('?')[0].split('/').filter(Boolean).pop();
    this.nombreArchivoPlantilla = this.obtenerPlantilla(rutaActual);
  }

  private obtenerPlantilla(rutaActual?: string): string | null {
    if (this.plantilla) {
      return this.plantilla;
    }

    if (!rutaActual) {
      return null;
    }

    return this.plantillasPorRuta[rutaActual] ?? null;
  }

  onArchivoSeleccionado(event: Event): void {
    this.archivoChange.emit();
    const input = event.target as HTMLInputElement;
    const archivo = input.files?.item(0) ?? null;

    this.formulario.controls.archivo.setValue(archivo);
    this.formulario.controls.archivo.markAsTouched();

    this.nombreArchivo = archivo?.name ?? 'Ningún archivo seleccionado';
    if (this.validarArchivo() && archivo) {
      this.archivoSeleccionado.emit(archivo);
    }
  }

  setFormStatus(status: FormStatus): void {
    if (status === 'processing') {
      this.procesando = true;
      this.importacionDeshabilitada = true;
      this.etiquetaImportacion = 'Procesando...';
      this.formulario.disable({ emitEvent: false });
    } else if (status === 'newfile') {
      this.importacionDeshabilitada = false;
      this.etiquetaImportacion = null;
    } else {
      this.limpiarArchivo();
      this.importacionDeshabilitada = true;
      this.etiquetaImportacion = status === 'error' || status === 'fail'
        ? 'Reintentar' : null;
      if (status !== 'fail') {
        this.procesando = false;
        this.formulario.enable({ emitEvent: false });
        this.configurarTercerFiltro();
        this.actualizarEstadoSociedad();
      }
    }
    this.changeDetector.markForCheck();
  }

  enableRetry(): void {
    this.importacionDeshabilitada = false;
    this.etiquetaImportacion = 'Reintentar';
    this.changeDetector.markForCheck();
  }

  private limpiarArchivo(): void {
    this.formulario.controls.archivo.reset(null);
    if (this.archivoInput) {
      this.archivoInput.nativeElement.value = '';
    }
    this.nombreArchivo = 'Ningún archivo seleccionado';
    this.mensajeArchivo = '';
    this.archivoValido = false;
  }

  private validarArchivoControl(control: AbstractControl<File | null>): ValidationErrors | null {
    const archivo = control.value;

    if (!archivo) {
      return { archivoRequerido: true };
    }

    const nombre = archivo.name.toLowerCase();
    const extensionValida = this.extensionesPermitidas.some((extension) =>
      nombre.endsWith(extension),
    );

    if (!extensionValida) {
      return { extensionInvalida: true };
    }

    if (archivo.size === 0) {
      return { archivoVacio: true };
    }

    const limiteBytes = this.limiteMb * 1024 * 1024;
    if (archivo.size > limiteBytes) {
      return { archivoDemasiadoGrande: true };
    }

    return null;
  }

  validarArchivo(): boolean {
    const control = this.formulario.controls.archivo;
    control.updateValueAndValidity();

    if (control.hasError('archivoRequerido')) {
      this.archivoValido = false;
      this.mensajeArchivo = 'Debe seleccionar un archivo.';
      return false;
    }

    if (control.hasError('extensionInvalida')) {
      this.archivoValido = false;
      this.mensajeArchivo = 'Solo se permiten archivos CSV o XLSX.';
      return false;
    }

    if (control.hasError('archivoVacio')) {
      this.archivoValido = false;
      this.mensajeArchivo = 'El archivo no puede estar vacío.';
      return false;
    }

    if (control.hasError('archivoDemasiadoGrande')) {
      this.archivoValido = false;
      this.mensajeArchivo = `El archivo supera el límite de ${this.limiteMb} MB.`;
      return false;
    }

    this.archivoValido = true;
    this.mensajeArchivo = this.soloTodas || this.mostrarProgreso ? '' : 'Archivo válido.';
    return true;
  }

  descargarPlantilla(): void {
    if (!this.nombreArchivoPlantilla) {
      return;
    }

    const enlace = document.createElement('a');
    enlace.href = `/TemplateFiles/${encodeURIComponent(this.nombreArchivoPlantilla)}`;
    enlace.download = this.nombreArchivoPlantilla;
    enlace.rel = 'noopener';
    enlace.click();
  }

  iniciarImportacion(): void {
    if (this.validarArchivo() && this.formulario.valid) {
      const archivo = this.formulario.controls.archivo.value;
      if (archivo) {
        this.importar.emit(archivo);
      }
    }
  }

  private configurarTercerFiltro(): void {
    if (!this.formulario) {
      return;
    }

    const control = this.formulario.controls.tercerFiltro;

    if (this.mostrarTercerFiltro) {
      control.enable();
    } else {
      control.disable();
      control.setValue(null);
    }
  }
}

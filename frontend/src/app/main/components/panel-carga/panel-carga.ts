import {
  Component,
  DestroyRef,
  EventEmitter,
  inject,
  Input,
  OnChanges,
  OnDestroy,
  OnInit,
  Output,
  SimpleChanges,
} from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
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
import { SharedService } from '../../../shared/shared.service';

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
  private readonly destroyRef = inject(DestroyRef);
  private readonly shared = inject(SharedService);

  // Indican si la página contenedora provee los catálogos mediante bindings.
  private sociedadesProvistas = false;
  private divisionesProvistas = false;

  @Input() sociedades: PanelCargaOption[] = [];
  @Input() divisiones: PanelCargaOption[] = [];
  @Input() limiteMb = 10;
  @Input() plantilla: string | null = null;
  @Input() titulo = 'Seleccione archivo a cargar';
  @Input() etiquetaSociedad = 'Sociedad';
  @Input() etiquetaDivision = 'División de Personal';
  @Input() etiquetaArchivo = 'Archivo';
  @Input() etiquetaImportar = 'Iniciar Importación';
  @Input() cargando = false;
  @Input() estadoProgreso: string | null = null;
  @Input() mostrarEstado = true;
  readonly estadoCarga = toSignal(this.shared.formState$, { requireSync: true });
  @Input() mostrarTercerFiltro = false;
  @Input() etiquetaTercerFiltro = 'Filtro adicional';
  @Input() tercerFiltroOpciones: PanelCargaOption[] = [];

  readonly extensionesPermitidas = ['.csv', '.xlsx'];

  nombreArchivo = 'Ningún archivo seleccionado';
  mensajeArchivo = '';
  archivoValido = false;

  @Output() sociedadChange = new EventEmitter<string | number | null>();
  @Output() divisionChange = new EventEmitter<string | number | null>();
  @Output() tercerFiltroChange = new EventEmitter<string | number | null>();
  @Output() importar = new EventEmitter<File>();
  @Output() archivoChange = new EventEmitter<void>();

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
  nombreArchivoPlantilla: string | null = null;

  constructor(
    private readonly router: Router,
    private readonly formBuilder: FormBuilder,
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
      this.formulario.controls.division.setValue(null);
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

  ngOnChanges(changes: SimpleChanges): void {
    if (changes['sociedades']) {
      this.sociedadesProvistas = true;
    }

    if (changes['divisiones']) {
      this.divisionesProvistas = true;
    }

    if (changes['plantilla']) {
      this.actualizarPlantillaPorRuta();
    }

    if (
      changes['mostrarTercerFiltro'] ||
      changes['etiquetaTercerFiltro'] ||
      changes['tercerFiltroOpciones']
    ) {
      this.configurarTercerFiltro();
    }
  }

  ngOnInit(): void {
    // Si la página no provee las sociedades, el panel las carga por sí mismo.
    if (!this.sociedadesProvistas) {
      this.shared
        .loadSocieties()
        .pipe(takeUntilDestroyed(this.destroyRef))
        .subscribe({
          next: (opciones) => {
            this.sociedades = opciones.map((opcion) => ({
              value: opcion.value,
              label: opcion.text,
            }));
          },
          error: () => {
            this.sociedades = [];
          },
        });
    }
  }

  ngOnDestroy(): void {
    this.routerSubscription.unsubscribe();
  }

  private cargarDivisiones(sociedad: string | number | null): void {
    if (this.divisionesProvistas) {
      return;
    }

    this.divisiones = [];

    if (sociedad === null || sociedad === '') {
      return;
    }

    this.shared
      .loadPersonnelDivisions(String(sociedad))
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (divisiones) => {
          this.divisiones = divisiones.map((division) => ({
            value: division.personalDivision,
            label: division.description,
          }));
        },
        error: () => {
          this.divisiones = [];
        },
      });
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
    this.validarArchivo();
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
    this.mensajeArchivo = 'Archivo válido.';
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

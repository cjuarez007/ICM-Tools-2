import { Component, EventEmitter, Input, OnChanges, OnDestroy, Output, SimpleChanges } from '@angular/core';
import { AbstractControl, FormBuilder, FormControl, FormGroup, ValidationErrors, Validators } from '@angular/forms';
import { NavigationEnd, Router } from '@angular/router';
import { filter, Subscription } from 'rxjs';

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
export class PanelCarga implements OnChanges, OnDestroy {
  @Input() sociedades: PanelCargaOption[] = [];
  @Input() divisiones: PanelCargaOption[] = [];
  @Input() limiteMb = 10;
  @Input() plantilla: string | null = null;
  @Input() etiquetaSociedad = 'Sociedad';
  @Input() etiquetaDivision = 'División de Personal';
  @Input() etiquetaArchivo: string | null = null;

  readonly extensionesPermitidas = ['.csv', '.xlsx'];

  nombreArchivo = 'Ningún archivo seleccionado';
  mensajeArchivo = '';
  archivoValido = false;

  @Output() sociedadChange = new EventEmitter<string | number | null>();
  @Output() divisionChange = new EventEmitter<string | number | null>();
  @Output() importar = new EventEmitter<File>();

  readonly formulario: FormGroup<{
    sociedad: FormControl<string | number | null>;
    division: FormControl<string | number | null>;
    archivo: FormControl<File | null>;
  }>;

  private readonly plantillasPorRuta: Record<string, string> = {
    'BonosTransporte': 'ICMToolsPlantilla_BonosTransporte.xlsx',
    'EmpleadosLideres': 'ICMToolsPlantilla_EmpleadosLideres.xlsx',
    'Enfoque': 'ICMToolsPlantilla_Enfoque.xlsx',
    'ExceptionsUpload': 'ICMToolsPlantilla_Excepciones.xlsx',
    'MultiTiendaFijoEntrada': 'ICMToolsPlantilla_MultiTiendaFijoEntrada.xlsx',
    'PagosManualesCarga': 'ICMToolsPlantilla_PagosManuales.xlsx',
    'TiendasUpload': 'ICMToolsPlantilla_Tiendas.xlsx',
    'TiendasGanadoras': 'ICMToolsPlantilla_TiendasGanadoras.xlsx',
    'MTTVEntradaEnfoque': 'ICMToolsPlantilla_MTTVEntradaEnfoque.xlsx',
    'MTTVEntradaVentas': 'ICMToolsPlantilla_MTTVEntradaVentas.xlsx',
    'MTTVEntrada': 'ICMToolsPlantilla_MTTVEntrada.xlsx',
    'EmpleadosActivos': 'ICMToolsPlantilla_EmpleadoActivo.xlsx',
    'MontoDistribuibleCategoria': 'ICMToolsPlantilla_MontoDistribuible_CCNOM.xlsx',
    'VentaMonto': 'ICMToolsPlantilla_VentaMonto_CCNOM.xlsx',
    'VentaUnidadesCategoria': 'ICMToolsPlantilla_VentaUnidades_118A.xlsx',
    'PorcentajeVenta': 'ICMToolsPlantilla_PorcentajeVenta.xlsx',
    'ConfiguracionDistribuciones': 'ICMToolsPlantilla_ConfiguracionDistribuciones.xlsx',
    'ConfigSalesPercentageCarga': 'ICMToolsPlantilla_ConfiguracionPorcentajeVentas.xlsx',
    'HistEmpleadosActivos': 'ICMToolsPlantilla_HistEmpleadosActivos.xlsx',
    'ImportMetas': 'ICMToolsPlantilla_Metas.xlsx',
    'ImportVentas': 'ICMToolsPlantilla_Ventas.xlsx',
  };

  private readonly etiquetasArchivoPorRuta: Record<string, string> = {
    'home': 'Archivo de Tiendas',
    'BonosTransporte': 'Archivo de Bonos de Transporte',
    'CierreVirtual': 'Archivo de Cierre Virtual',
    'EmpleadosLideres': 'Archivo de Empleados Líderes',
    'Enfoque': 'Archivo de Enfoque',
    'ExceptionsUpload': 'Archivo de Excepciones',
    'MultiTiendaFijoEntrada': 'Archivo de Multi Tienda',
    'PagosManualesCarga': 'Archivo de Pagos Manuales',
    'TiendasUpload': 'Archivo de Tiendas',
    'TiendasGanadoras': 'Archivo de Tiendas Ganadoras',
    'MTTVEntradaEnfoque': 'Archivo de MTTV Entrada Enfoque',
    'MTTVEntradaVentas': 'Archivo de MTTV Entrada Ventas',
    'MTTVEntrada': 'Archivo de MTTV Entrada',
    'EmpleadosActivos': 'Archivo de Empleados Activos',
    'MontoDistribuibleCategoria': 'Archivo de Monto Distribuible',
    'VentaMonto': 'Archivo de Venta por Monto',
    'VentaUnidadesCategoria': 'Archivo de Venta por Unidades',
    'PorcentajeVenta': 'Archivo de Porcentaje de Venta',
    'ConfiguracionDistribuciones': 'Archivo de Configuración de Distribuciones',
    'ConfigSalesPercentageCarga': 'Archivo de Porcentaje de Ventas',
    'HistEmpleadosActivos': 'Archivo de Historial de Empleados Activos',
    'ImportMetas': 'Archivo de Metas',
    'ImportVentas': 'Archivo de Ventas',
  };

  private routerSubscription: Subscription;
  nombreArchivoPlantilla: string | null = null;
  etiquetaArchivoActual = 'Archivo de Tiendas';

  constructor(
    private readonly router: Router,
    private readonly formBuilder: FormBuilder,
  ) {
    this.formulario = this.formBuilder.group({
      sociedad: this.formBuilder.control<string | number | null>(null),
      division: this.formBuilder.control<string | number | null>(null),
      archivo: this.formBuilder.control<File | null>(null, [
        Validators.required,
        (control: AbstractControl<File | null>): ValidationErrors | null =>
          this.validarArchivoControl(control),
      ]),
    });

    this.routerSubscription = this.router.events
      .pipe(filter((event): event is NavigationEnd => event instanceof NavigationEnd))
      .subscribe(() => this.actualizarLabelsDeRuta());

    this.formulario.controls.sociedad.valueChanges.subscribe((value) => {
      this.sociedadChange.emit(value);
    });

    this.formulario.controls.division.valueChanges.subscribe((value) => {
      this.divisionChange.emit(value);
    });

    this.actualizarLabelsDeRuta();
  }

  ngOnChanges(changes: SimpleChanges): void {
    if (changes['plantilla'] || changes['etiquetaArchivo'] || changes['etiquetaSociedad'] || changes['etiquetaDivision']) {
      this.actualizarLabelsDeRuta();
    }
  }

  ngOnDestroy(): void {
    this.routerSubscription.unsubscribe();
  }

  private actualizarLabelsDeRuta(): void {
    const rutaActual = this.router.url.split('?')[0].split('/').filter(Boolean).pop();
    this.nombreArchivoPlantilla = this.obtenerPlantilla(rutaActual);

    if (this.etiquetaArchivo) {
      this.etiquetaArchivoActual = this.etiquetaArchivo;
    } else {
      this.etiquetaArchivoActual = rutaActual
        ? this.etiquetasArchivoPorRuta[rutaActual] ?? 'Archivo'
        : 'Archivo de Tiendas';
    }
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
}

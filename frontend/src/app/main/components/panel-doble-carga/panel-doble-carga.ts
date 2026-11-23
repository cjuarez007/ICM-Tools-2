import {
  Component,
  EventEmitter,
  Input,
  OnDestroy,
  Output,
} from '@angular/core';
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

@Component({
  selector: 'component-panel-doble-carga',
  standalone: false,
  styleUrl: './panel-doble-carga.css',
  templateUrl: './panel-doble-carga.html',
})
export class PanelDobleCarga implements OnDestroy {
  @Input() limiteMb = 10;
  @Input() plantilla: string | null = null;
  @Input() etiquetaPrimerArchivo = 'Archivo principal';
  @Input() etiquetaSegundoArchivo = 'Archivo secundario';

  @Output() primerArchivoChange = new EventEmitter<File | null>();
  @Output() segundoArchivoChange = new EventEmitter<File | null>();
  @Output() importar = new EventEmitter<{
    primerArchivo: File;
    segundoArchivo: File;
  }>();

  readonly extensionesPermitidas = ['.csv', '.xlsx'];

  readonly formulario: FormGroup<{
    primerArchivo: FormControl<File | null>;
    segundoArchivo: FormControl<File | null>;
  }>;

  mensajePrimerArchivo = '';
  mensajeSegundoArchivo = '';
  primerArchivoValido = false;
  segundoArchivoValido = false;

  private routerSubscription: Subscription;
  nombreArchivoPlantilla: string | null = null;

  constructor(
    private readonly router: Router,
    formBuilder: FormBuilder,
  ) {
    this.formulario = formBuilder.group({
      primerArchivo: formBuilder.control<File | null>(null, [
        Validators.required,
        (control: AbstractControl<File | null>): ValidationErrors | null =>
          this.validarArchivoControl(control),
      ]),
      segundoArchivo: formBuilder.control<File | null>(null, [
        Validators.required,
        (control: AbstractControl<File | null>): ValidationErrors | null =>
          this.validarArchivoControl(control),
      ]),
    });

    this.routerSubscription = this.router.events
      .pipe(filter((event): event is NavigationEnd => event instanceof NavigationEnd))
      .subscribe(() => this.actualizarPlantillaPorRuta());

    this.actualizarPlantillaPorRuta();
  }

  ngOnDestroy(): void {
    this.routerSubscription.unsubscribe();
  }

  onPrimerArchivoSeleccionado(event: Event): void {
    const archivo = this.obtenerArchivo(event);
    this.formulario.controls.primerArchivo.setValue(archivo);
    this.formulario.controls.primerArchivo.markAsTouched();
    this.primerArchivoValido = this.validarArchivoControlConMensaje(
      this.formulario.controls.primerArchivo,
      'primer',
    );
    this.primerArchivoChange.emit(archivo);
  }

  onSegundoArchivoSeleccionado(event: Event): void {
    const archivo = this.obtenerArchivo(event);
    this.formulario.controls.segundoArchivo.setValue(archivo);
    this.formulario.controls.segundoArchivo.markAsTouched();
    this.segundoArchivoValido = this.validarArchivoControlConMensaje(
      this.formulario.controls.segundoArchivo,
      'segundo',
    );
    this.segundoArchivoChange.emit(archivo);
  }

  private obtenerArchivo(event: Event): File | null {
    const input = event.target as HTMLInputElement;
    return input.files?.item(0) ?? null;
  }

  private validarArchivoControl(
    control: AbstractControl<File | null>,
  ): ValidationErrors | null {
    const archivo = control.value;

    if (!archivo) {
      return { archivoRequerido: true };
    }

    const nombre = archivo.name.toLowerCase();
    if (!this.extensionesPermitidas.some((extension) => nombre.endsWith(extension))) {
      return { extensionInvalida: true };
    }

    if (archivo.size === 0) {
      return { archivoVacio: true };
    }

    if (archivo.size > this.limiteMb * 1024 * 1024) {
      return { archivoDemasiadoGrande: true };
    }

    return null;
  }

  private validarArchivoControlConMensaje(
    control: AbstractControl<File | null>,
    tipo: 'primer' | 'segundo',
  ): boolean {
    control.updateValueAndValidity();

    let mensaje = '';

    if (control.hasError('archivoRequerido')) {
      mensaje = 'Debe seleccionar un archivo.';
    } else if (control.hasError('extensionInvalida')) {
      mensaje = 'Solo se permiten archivos CSV o XLSX.';
    } else if (control.hasError('archivoVacio')) {
      mensaje = 'El archivo no puede estar vacío.';
    } else if (control.hasError('archivoDemasiadoGrande')) {
      mensaje = `El archivo supera el límite de ${this.limiteMb} MB.`;
    } else {
      mensaje = 'Archivo válido.';
    }

    if (tipo === 'primer') {
      this.mensajePrimerArchivo = mensaje;
    } else {
      this.mensajeSegundoArchivo = mensaje;
    }

    return control.valid;
  }

  private actualizarPlantillaPorRuta(): void {
    const rutaActual = this.router.url.split('?')[0].split('/').filter(Boolean).pop();
    this.nombreArchivoPlantilla = this.plantilla ?? null;

    if (!this.nombreArchivoPlantilla && rutaActual) {
      this.nombreArchivoPlantilla = this.obtenerPlantillaPorRuta(rutaActual);
    }
  }

  private obtenerPlantillaPorRuta(rutaActual: string): string | null {
    const plantillasPorRuta: Record<string, string> = {
      BonosTransporte: 'ICMToolsPlantilla_BonosTransporte.xlsx',
      ExceptionsUpload: 'ICMToolsPlantilla_Excepciones.xlsx',
      ImportMetas: 'ICMToolsPlantilla_Metas.xlsx',
      ImportVentas: 'ICMToolsPlantilla_Ventas.xlsx',
    };

    return plantillasPorRuta[rutaActual] ?? null;
  }

  descargarPlantilla(): void {
    if (!this.nombreArchivoPlantilla) {
      return;
    }

    const enlace = document.createElement('a');
    enlace.href = `/TemplateFiles/${encodeURIComponent(this.nombreArchivoPlantilla)}`;
    enlace.download = this.nombreArchivoPlantilla;
    enlace.click();
  }

  iniciarImportacion(): void {
    const primerArchivo = this.formulario.controls.primerArchivo.value;
    const segundoArchivo = this.formulario.controls.segundoArchivo.value;

    if (
      this.validarArchivoControlConMensaje(
        this.formulario.controls.primerArchivo,
        'primer',
      ) &&
      this.validarArchivoControlConMensaje(
        this.formulario.controls.segundoArchivo,
        'segundo',
      ) &&
      primerArchivo &&
      segundoArchivo
    ) {
      this.importar.emit({ primerArchivo, segundoArchivo });
    }
  }
}

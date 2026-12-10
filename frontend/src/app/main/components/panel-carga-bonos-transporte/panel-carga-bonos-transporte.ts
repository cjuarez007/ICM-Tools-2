import { Component, DestroyRef, EventEmitter, Input, Output, SimpleChanges, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl } from '@angular/forms';
import { FormStatus } from '../../../shared/shared.models';
import { PanelCarga } from '../panel-carga/panel-carga';

@Component({
  selector: 'component-panel-carga-bonos-transporte',
  standalone: false,
  styleUrls: ['../panel-carga/panel-carga.css', './panel-carga-bonos-transporte.css'],
  templateUrl: './panel-carga-bonos-transporte.html',
})
export class PanelCargaBonosTransporte extends PanelCarga {
  @Input() mensajeDivisionSinSociedad = 'Seleccione una Sociedad para continuar';
  @Input() importacionDisponible = true;
  @Input() tercerFiltroCargando = false;
  @Input() errorTercerFiltro = '';
  @Input() sociedadesExternasCargando = false;
  @Input() errorSociedadesExternas = '';
  @Input() divisionesCargando = false;
  @Input() errorDivisiones = '';
  @Input() errorSeleccionArchivo = false;
  @Input() lote: number | null = null;
  @Output() divisionesChange = new EventEmitter<(string | number)[] | null>();
  @Output() archivoInvalido = new EventEmitter<string | null>();

  readonly divisionesSeleccionadas = new FormControl<(string | number)[] | null>(null);
  private readonly destroyRef = inject(DestroyRef);

  override onArchivoSeleccionado(event: Event): void {
    super.onArchivoSeleccionado(event);
    if (this.formulario.controls.archivo.invalid) {
      const control = this.formulario.controls.archivo;
      this.archivoInvalido.emit(
        control.hasError('extensionInvalida')
          ? 'Error al cargar el archivo: Tipo de archivo inválido (Solo .xlsx y .csv).'
          : control.hasError('archivoVacio') || control.hasError('archivoDemasiadoGrande')
            ? this.mensajeArchivo : null,
      );
    }
  }

  override ngOnInit(): void {
    super.ngOnInit();
    this.actualizarSociedadesExternas();
    this.actualizarEstadoDivisiones();
    this.formulario.controls.sociedad.valueChanges
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(() => this.divisionesSeleccionadas.setValue(null));
    this.divisionesSeleccionadas.valueChanges
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((values) => this.divisionesChange.emit(values == null ? null : [...values]));
  }

  override ngOnChanges(changes: SimpleChanges): void {
    super.ngOnChanges(changes);
    if (changes['soloTodas']) {
      this.divisionesSeleccionadas.setValue(this.soloTodas ? [-1] : null);
    }
    this.actualizarSociedadesExternas();
    this.actualizarEstadoDivisiones();
  }

  override setFormStatus(status: FormStatus): void {
    super.setFormStatus(status);
    this.actualizarEstadoDivisiones();
    this.actualizarSociedadesExternas();
  }

  private actualizarEstadoDivisiones(): void {
    const sociedad = this.formulario.controls.sociedad.value;
    if (this.procesando || this.divisionesCargando || this.errorDivisiones
        || (!this.soloTodas && (sociedad == null || sociedad === '' || sociedad === '-1' || sociedad === -1))) {
      this.divisionesSeleccionadas.disable({ emitEvent: false });
    } else {
      this.divisionesSeleccionadas.enable({ emitEvent: false });
    }
  }

  private actualizarSociedadesExternas(): void {
    if (this.sociedades === undefined) {
      return;
    }
    this.sociedadesCargando = this.sociedadesExternasCargando;
    this.errorSociedades = this.errorSociedadesExternas;
    if (this.procesando || this.sociedadesCargando || this.errorSociedades) {
      this.formulario.controls.sociedad.disable({ emitEvent: false });
    } else {
      this.formulario.controls.sociedad.enable({ emitEvent: false });
    }
  }

  override iniciarImportacion(): void {
    if (this.importacionDisponible) {
      super.iniciarImportacion();
    }
  }
}

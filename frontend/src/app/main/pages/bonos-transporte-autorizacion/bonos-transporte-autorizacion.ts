import { DOCUMENT } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectorRef, Component, DestroyRef, ElementRef, OnInit, QueryList, Renderer2, TemplateRef, ViewChild, ViewChildren, ViewContainerRef, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { SharedService } from '../../../shared/shared.service';
import { PeriodResponse } from '../../../shared/shared.models';
import { BonosTransporteService } from '../bonos-transporte/bonos-transporte.service';
import { BonosTransporteAutorizacionService } from './bonos-transporte-autorizacion.service';

const COLUMNAS_HISTORIAL = [
  { campo: 'Lote', titulo: 'Lote' },
  { campo: 'Empleado', titulo: 'Empleado' },
  { campo: 'Nombre', titulo: 'Nombre' },
  { campo: 'CCNom', titulo: 'CCNom' },
  { campo: 'Sociedad', titulo: 'Sociedad' },
  { campo: 'DivisionPersonal', titulo: 'Divisi\u00f3n' },
  { campo: 'Tienda', titulo: 'Tienda' },
  { campo: 'Excepcion', titulo: 'Excepci\u00f3n' },
  { campo: 'Monto', titulo: 'Monto' },
] as const;

type CampoHistorial = (typeof COLUMNAS_HISTORIAL)[number]['campo'];
type FilaBonos = Record<string, unknown>;
type IconoEstatus = 'cargando' | 'cargado' | 'autorizado' | 'rechazado' | 'invalido';
type ColorEstatus = 'warning' | 'danger' | 'success';

@Component({
  selector: 'app-bonos-transporte-autorizacion',
  standalone: false,
  styleUrl: './bonos-transporte-autorizacion.css',
  templateUrl: './bonos-transporte-autorizacion.html',
  providers: [BonosTransporteAutorizacionService, BonosTransporteService],
})
export class BonosTransporteAutorizacion implements OnInit {
  @ViewChild('formularioRechazoLote', { static: true }) private formularioRechazoLote!: TemplateRef<unknown>;
  @ViewChild('selectorPeriodo') private selectorPeriodo?: ElementRef<HTMLSelectElement>;
  @ViewChild('botonBuscar') private botonBuscar?: ElementRef<HTMLButtonElement>;
  @ViewChildren('botonLote') private botonesLote!: QueryList<ElementRef<HTMLButtonElement>>;
  private readonly changeDetector = inject(ChangeDetectorRef);
  private readonly vistas = inject(ViewContainerRef);
  private readonly renderer = inject(Renderer2);
  private readonly documento = inject(DOCUMENT);
  readonly folioRechazo = signal('');
  readonly comentariosRechazo = signal('');
  private readonly autorizacion = inject(BonosTransporteAutorizacionService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly router = inject(Router);
  private readonly bonosTransporte = inject(BonosTransporteService);
  private readonly shared = inject(SharedService);
  readonly periodos = signal<PeriodResponse[]>([]);
  readonly periodosCargando = signal(false);
  readonly errorPeriodos = signal('');
  readonly sinPermisos = signal(false);
  readonly tienePermiso = signal(false);
  readonly errorAcceso = signal('');
  readonly columnasHistorial = COLUMNAS_HISTORIAL;
  readonly historial = signal<FilaBonos[]>([]);
  readonly filtrados = signal<FilaBonos[]>([]);
  readonly detalle = signal<FilaBonos[]>([]);
  readonly periodo = signal('');
  readonly lote = signal<unknown>(null);
  readonly loteSeleccionado = signal<unknown>(null);
  readonly versionHistorial = signal(0);
  readonly versionDetalle = signal(0);
  readonly pagina = signal(1);
  readonly campoOrden = signal<CampoHistorial | ''>('');
  readonly direccionOrden = signal<1 | -1>(1);
  readonly mensaje = signal('');
  readonly mensajeEsError = signal(false);
  readonly mostrarHistorial = signal(true);
  readonly mostrarResumen = signal(false);
  readonly mostrarTabla = signal(false);
  readonly mostrarDetalle = signal(false);
  readonly exportarHabilitado = signal(false);
  readonly exportarDetalleHabilitado = signal(false);
  readonly buscando = signal(false);
  readonly mostrarAvisoPeriodo = signal(false);
  readonly ocupado = signal(false);
  readonly filtroGeneral = signal('');
  readonly resumen = signal({
    cantidadLotes: '\u2014',
    cantidadRegistros: '\u2014',
    montoTotal: '\u2014',
    mensaje: '',
  });
  readonly estatusLote = signal<unknown>('\u2014');
  readonly informacionLote = signal({
    usuario: '\u2014', periodo: '\u2014', division: '\u2014', fechaCarga: '\u2014', registros: '\u2014',
  });
  readonly mostrarResolucion = signal(false);
  readonly resolucionLote = signal({
    usuario: '\u2014', fecha: '\u2014', comentarios: 'Sin comentarios.', rechazado: false,
  });
  readonly tamanoPagina = signal(100);
  readonly totalPaginas = computed(() => Math.max(1, Math.ceil(this.filtrados().length / this.tamanoPagina())));
  readonly filasPagina = computed(() => {
    const inicio = (this.pagina() - 1) * this.tamanoPagina();
    return this.filtrados().slice(inicio, inicio + this.tamanoPagina());
  });
  readonly paginasVisibles = computed(() => {
    const primero = Math.max(1, Math.min(this.pagina() - 2, this.totalPaginas() - 4));
    const ultimo = Math.min(this.totalPaginas(), primero + 4);
    return Array.from({ length: ultimo - primero + 1 }, (_, indice) => primero + indice);
  });
  readonly conteoHistorial = computed(() => {
    const total = this.filtrados().length;
    const inicio = (this.pagina() - 1) * this.tamanoPagina();
    const original = this.historial().length;
    return `Mostrando de ${total ? inicio + 1 : 0} a ${Math.min(inicio + this.tamanoPagina(), total)} de ${total.toLocaleString('en-US')} registros` +
      (total !== original ? ` (filtrados de ${original.toLocaleString('en-US')})` : '');
  });

  async buscar(selectorPeriodo: HTMLSelectElement): Promise<void> {
    this.limpiarHistorial();
    const seleccionado = selectorPeriodo.value;
    if (!seleccionado) {
      this.mostrarAvisoPeriodo.set(true);
      selectorPeriodo.focus();
      return;
    }

    const version = this.versionHistorial();
    this.buscando.set(true);
    this.ocupado.set(true);
    this.mostrarMensaje('Obteniendo informaci\u00f3n\u2026', false);
    const resultados = await Promise.allSettled([
      this.consultarFilas('obtenerPendientesPorAutorizar', seleccionado),
      this.consultarFilas('obtenerResumen', seleccionado),
    ]);
    if (version !== this.versionHistorial()) {
      return;
    }
    this.buscando.set(false);
    this.ocupado.set(false);
    const [pendientes, resumen] = resultados;
    if (pendientes.status === 'rejected') {
      this.mostrarMensaje(this.mensajeErrorConsulta(pendientes.reason), true);
      return;
    }
    this.historial.set(pendientes.value);
    this.periodo.set(seleccionado);
    this.renderizarHistorial();
    this.mostrarTabla.set(true);
    if (resumen.status === 'fulfilled') {
      this.renderizarResumen(resumen.value);
      this.mostrarMensaje('', false);
    } else {
      this.renderizarResumen([]);
      this.resumen.update((actual) => ({
        ...actual,
        mensaje: 'No se pudo cargar el resumen. Pulsa Mostrar reporte para reintentar.',
      }));
      this.mostrarMensaje(this.mensajeErrorConsulta(resumen.reason), true);
    }
  }

  private async consultarFilas(action: string, periodo: string): Promise<FilaBonos[]> {
    const filas = await this.consultar(action, { Period: periodo });
    if (!filas.every((fila): fila is FilaBonos =>
      typeof fila === 'object' && fila !== null && !Array.isArray(fila))) {
      throw new Error('La respuesta de la consulta no tiene el formato esperado.');
    }
    return filas;
  }

  private mensajeErrorConsulta(error: unknown): string {
    return error instanceof Error ? error.message : 'No se pudo completar la consulta. Intenta nuevamente.';
  }

  renderizarResumen(datos: readonly (FilaBonos | null | undefined)[]): void {
    const resumen = datos[0] || {};
    this.resumen.set({
      cantidadLotes: this.formatearValorResumen(resumen['CantidadLotes'], false),
      cantidadRegistros: this.formatearValorResumen(resumen['TotalRegistros'], false),
      montoTotal: this.formatearValorResumen(resumen['MontoTotal'], true),
      mensaje: datos.length ? '' : 'No hay resumen disponible para este periodo.',
    });
    this.mostrarResumen.set(true);
  }

  private formatearValorResumen(valor: unknown, esMonto: boolean): string {
    if (valor == null || valor === '' || !Number.isFinite(Number(valor))) {
      return '\u2014';
    }
    return esMonto
      ? '$' + Number(valor).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
      : Number(valor).toLocaleString('es-MX', { maximumFractionDigits: 0 });
  }

  renderizarHistorial(): void {
    const busqueda = this.filtroGeneral().trim().toLocaleLowerCase('es-MX');
    const filas = this.historial().filter((fila) => this.columnasHistorial.some(({ campo }) =>
      this.texto(fila[campo]).toLocaleLowerCase('es-MX').includes(busqueda) ||
      this.mostrarValorHistorial(campo, fila[campo]).toLocaleLowerCase('es-MX').includes(busqueda)));
    const campo = this.campoOrden();
    if (campo) {
      filas.sort((a, b) => {
        if (campo === 'Monto' || campo === 'Excepcion') {
          return this.direccionOrden() * (this.valorNumerico(a[campo]) - this.valorNumerico(b[campo]));
        }
        return this.direccionOrden() * this.texto(a[campo]).localeCompare(
          this.texto(b[campo]), 'es-MX', { numeric: true },
        );
      });
    }
    this.filtrados.set(filas);
    this.pagina.set(Math.min(this.pagina(), this.totalPaginas()));
    this.exportarHabilitado.set(filas.length > 0);
  }

  cambiarFiltro(valor: string): void {
    this.filtroGeneral.set(valor);
    this.pagina.set(1);
    this.renderizarHistorial();
  }

  cambiarTamanoPagina(valor: string): void {
    this.tamanoPagina.set(Number(valor) || 10);
    this.pagina.set(1);
    this.renderizarHistorial();
  }

  ordenarHistorial(campo: CampoHistorial): void {
    this.direccionOrden.set(this.campoOrden() === campo ? (this.direccionOrden() === 1 ? -1 : 1) : 1);
    this.campoOrden.set(campo);
    this.pagina.set(1);
    this.renderizarHistorial();
  }

  regresarHistorial(): void {
    this.versionDetalle.update((version) => version + 1);
    this.mostrarMensaje('', false);
    this.mostrarDetalle.set(false);
    this.mostrarHistorial.set(true);
    this.changeDetector.detectChanges();
    const anterior = this.botonesLote.find((boton) =>
      boton.nativeElement.dataset['lote'] === this.texto(this.lote()));
    (anterior ?? this.botonBuscar)?.nativeElement.focus();
  }

  cambiarPagina(pagina: number): void {
    if (pagina < 1 || pagina > this.totalPaginas()) {
      return;
    }
    this.pagina.set(pagina);
    this.renderizarHistorial();
  }

  valorCeldaHistorial(campo: string, valor: unknown): string {
    if (campo === 'Monto' || campo === 'Excepcion') {
      return Number(valor).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
    }
    if (campo === 'DivisionesPersonal') {
      return this.mostrarDivisiones(valor, this.filtroGeneral().trim().toLocaleLowerCase('es-MX'));
    }
    return this.mostrarValorHistorial(campo, valor);
  }

  limpiarHistorial(): void {
    this.versionHistorial.update((version) => version + 1);
    this.versionDetalle.update((version) => version + 1);
    this.historial.set([]);
    this.filtrados.set([]);
    this.detalle.set([]);
    this.periodo.set('');
    this.lote.set(null);
    this.loteSeleccionado.set(null);
    this.mostrarHistorial.set(true);
    this.mostrarResumen.set(false);
    this.mostrarTabla.set(false);
    this.mostrarDetalle.set(false);
    this.exportarHabilitado.set(false);
    this.exportarDetalleHabilitado.set(false);
    this.buscando.set(false);
    this.mostrarAvisoPeriodo.set(false);
    this.ocupado.set(false);
    this.filtroGeneral.set('');
    this.pagina.set(1);
    this.mostrarMensaje('', false);
  }

  texto(valor: unknown): string {
    return valor == null ? '' : String(valor);
  }

  exportarDetalle(): void {
    if (this.detalle().length) {
      const columnas = this.columnasDetalle();
      this.descargar(
        this.detalle(),
        columnas,
        columnas.map((columna) => this.etiquetaDetalle(columna)),
        'BonoTransporte_Lote_' + this.lote() + '.csv',
      );
    }
  }

  exportarHistorial(): void {
    if (this.filtrados().length) {
      this.descargar(
        this.filtrados(),
        this.columnasHistorial.map(({ campo }) => campo),
        this.columnasHistorial.map(({ titulo }) => titulo),
        'BonosPorAutorizar_' + this.periodo().replace(/[^\w-]/g, '_') + '.csv',
      );
    }
  }

  descargar(datos: readonly FilaBonos[], columnas: readonly string[], etiquetas: readonly string[], nombreArchivo: string): void {
    const contenido = [etiquetas, ...datos.map((fila) => columnas.map((columna) => fila[columna]))]
      .map((fila) => fila.map((valor) => this.celdaCsv(valor)).join(',')).join('\r\n');
    // Excel requiere BOM UTF-16 LE y la directiva sep para conservar acentos y columnas.
    const csv = '\uFEFFsep=,\r\n' + contenido;
    const bytes = new Uint8Array(csv.length * 2);
    for (let indice = 0; indice < csv.length; indice++) {
      const codigo = csv.charCodeAt(indice);
      bytes[indice * 2] = codigo & 0xff;
      bytes[indice * 2 + 1] = codigo >>> 8;
    }
    const url = URL.createObjectURL(new Blob([bytes], { type: 'text/csv;charset=utf-16le;' }));
    const enlace: HTMLAnchorElement = this.renderer.createElement('a');
    try {
      this.renderer.setAttribute(enlace, 'href', url);
      this.renderer.setAttribute(enlace, 'download', nombreArchivo);
      this.renderer.appendChild(this.documento.body, enlace);
      enlace.click();
    } finally {
      if (enlace.parentNode) {
        this.renderer.removeChild(this.documento.body, enlace);
      }
      setTimeout(() => URL.revokeObjectURL(url), 1000);
    }
  }

  celdaCsv(valor: unknown): string {
    let celda = this.texto(valor);
    // Evita que Excel interprete valores de texto como formulas.
    if (typeof valor === 'string' && /^\s*[=+@-]/.test(celda)) {
      celda = "'" + celda;
    }
    return '"' + celda.replace(/"/g, '""') + '"';
  }

  valorNumerico(valor: unknown): number {
    return Number(this.texto(valor).replace(/[$,\s]/g, '')) || 0;
  }

  async confirmarAutorizacionPeriodo(selectorPeriodo: HTMLSelectElement): Promise<void> {
    const seleccionado = selectorPeriodo.value;
    if (!seleccionado) {
      this.mostrarAvisoPeriodo.set(true);
      selectorPeriodo.focus();
      return;
    }
    const { default: Swal } = await import('sweetalert2');
    if (!this.historial().length) {
      await Swal.fire({
        icon: 'info', title: 'Sin registros pendientes',
        text: 'No hay registros pendientes por autorizar.', confirmButtonText: 'Aceptar',
      });
      return;
    }
    const resultado = await Swal.fire({
      titleText: 'Autorizar Per\u00edodo ' + seleccionado,
      animation: false,
      text: 'Ingrese un comentario para la autorizaci\u00f3n',
      input: 'textarea', inputPlaceholder: 'Escriba su comentario...',
      inputAttributes: { 'aria-label': 'Comentario de autorizaci\u00f3n', maxlength: '500' },
      showCancelButton: true, confirmButtonText: 'Autorizar', cancelButtonText: 'Cancelar',
      confirmButtonColor: '#198754', reverseButtons: true,
      preConfirm: (comentario: string) => {
        if (!comentario || !comentario.trim()) {
          Swal.showValidationMessage('Debe capturar un comentario.');
          return false;
        }
        if (comentario.length > 500) {
          Swal.showValidationMessage('El comentario no puede superar los 500 caracteres.');
          return false;
        }
        return comentario.trim();
      },
    });
    if (resultado.isConfirmed && typeof resultado.value === 'string') {
      await this.autorizarPeriodo(seleccionado, resultado.value);
    }
  }

  async autorizarPeriodo(periodo: string, comentarios: string): Promise<void> {
    const { default: Swal } = await import('sweetalert2');
    try {
      const respuesta = await firstValueFrom(this.autorizacion.autorizarPeriodo(periodo, comentarios));
      this.filas(respuesta);
      const selector = this.selectorPeriodo?.nativeElement;
      if (!selector) {
        throw new Error('No se pudo actualizar la consulta del periodo.');
      }
      await this.buscar(selector);
      await Swal.fire({
        icon: 'success', title: 'Periodo autorizado',
        text: 'La autorizaci\u00f3n se realiz\u00f3 correctamente.', confirmButtonText: 'Aceptar',
      });
    } catch (error: unknown) {
      this.mostrarMensaje(error instanceof HttpErrorResponse && (error.status === 401 || error.redirected)
        ? 'Tu sesi\u00f3n termin\u00f3. Vuelve a iniciar sesi\u00f3n.'
        : 'Ocurri\u00f3 un error al autorizar el periodo.', true);
    }
  }

  async confirmarRechazoRegistro(empleado: unknown, detalle: unknown): Promise<void> {
    const { default: Swal } = await import('sweetalert2');
    const { value: comentario } = await Swal.fire<string>({
      titleText: 'Rechazar Empleado # ' + this.texto(empleado),
      text: 'Indique el motivo del rechazo',
      input: 'textarea',
      inputPlaceholder: 'Motivo del rechazo...',
      inputAttributes: { 'aria-label': 'Motivo del rechazo' },
      showCancelButton: true,
      confirmButtonText: 'Rechazar',
      cancelButtonText: 'Cancelar',
      confirmButtonColor: '#dc3545',
      reverseButtons: true,
      inputValidator: (valor) => !valor || !valor.trim() ? 'Debe indicar el motivo del rechazo' : undefined,
    });
    if (comentario) {
      await this.rechazarRegistro(detalle, comentario);
    }
  }

  async rechazarRegistro(detalle: unknown, comentario: string): Promise<void> {
    const { default: Swal } = await import('sweetalert2');
    try {
      const id = this.texto(detalle);
      if (!/^\d+$/.test(id) || Number(id) < 1) {
        throw new Error('El identificador del registro no es v\u00e1lido.');
      }
      const respuesta = await firstValueFrom(this.autorizacion.rechazarRegistro(id, comentario));
      this.filas(respuesta);
      const selector = this.selectorPeriodo?.nativeElement;
      if (!selector) {
        throw new Error('No se pudo actualizar la consulta del periodo.');
      }
      await this.buscar(selector);
      await Swal.fire({
        icon: 'success', title: 'Empleado rechazado',
        text: 'El empleado fue rechazado correctamente.', confirmButtonText: 'Aceptar',
      });
    } catch (error: unknown) {
      this.mostrarMensaje(error instanceof HttpErrorResponse && (error.status === 401 || error.redirected)
        ? 'Tu sesi\u00f3n termin\u00f3. Vuelve a iniciar sesi\u00f3n.'
        : 'Ocurri\u00f3 un error al rechazar el registro', true);
    }
  }

  async confirmarRechazoLote(selectorPeriodo: HTMLSelectElement): Promise<void> {
    const { default: Swal } = await import('sweetalert2');
    const periodo = selectorPeriodo.value;
    if (!periodo) {
      await Swal.fire({ icon: 'warning', title: 'Per\u00edodo requerido', text: 'Debe seleccionar un per\u00edodo.' });
      return;
    }
    if (!this.historial().length) {
      await Swal.fire({
        icon: 'warning', title: 'Sin informaci\u00f3n',
        text: 'No existen lotes pendientes por autorizar o rechazar.',
      });
      return;
    }
    this.folioRechazo.set('');
    this.comentariosRechazo.set('');
    const vista = this.vistas.createEmbeddedView(this.formularioRechazoLote);
    vista.detectChanges();
    const formulario = vista.rootNodes.find((nodo: unknown): nodo is HTMLElement => nodo instanceof HTMLElement);
    if (!formulario) {
      vista.destroy();
      throw new Error('No se pudo crear el formulario de rechazo de lote.');
    }
    try {
      const resultado = await Swal.fire({
        title: 'Rechazar Lote', html: formulario,
        animation: false,
        showCancelButton: true, confirmButtonText: 'Rechazar', cancelButtonText: 'Cancelar',
        confirmButtonColor: '#dc3545', reverseButtons: true,
        preConfirm: () => {
          const lote = this.folioRechazo();
          const comentarios = this.comentariosRechazo();
          const error = this.validarRechazoLote(lote, comentarios);
          if (error) {
            Swal.showValidationMessage(error);
            return false;
          }
          return { lote: Number(lote), comentarios: comentarios.trim() };
        },
      });
      if (resultado.isConfirmed && resultado.value) {
        await this.rechazarLote(resultado.value.lote, periodo, resultado.value.comentarios);
      }
    } finally {
      vista.destroy();
    }
  }

  validarRechazoLote(lote: string, comentarios: string): string {
    if (!lote) return 'Debe indicar el folio del lote.';
    if (!/^\d+$/.test(lote)) return 'El folio del lote debe ser num\u00e9rico.';
    if (Number(lote) < 1 || Number(lote) > 99999999) return 'El folio del lote no es v\u00e1lido.';
    if (!comentarios.trim()) return 'Debe capturar el motivo del rechazo.';
    if (comentarios.length > 500) return 'El comentario no puede superar los 500 caracteres.';
    return '';
  }

  async rechazarLote(lote: number, periodo: string, comentarios: string): Promise<void> {
    const { default: Swal } = await import('sweetalert2');
    try {
      const respuesta = await firstValueFrom(this.autorizacion.rechazarLote(lote, periodo, comentarios));
      if (typeof respuesta !== 'object' || respuesta === null ||
          !('success' in respuesta) || typeof respuesta.success !== 'boolean') {
        throw new Error('La respuesta del rechazo no tiene el formato esperado.');
      }
      if (!respuesta.success) {
        await Swal.fire({
          icon: 'warning', titleText: `No fue posible rechazar el lote # ${lote}.`,
          text: 'message' in respuesta && typeof respuesta.message === 'string'
            ? respuesta.message : 'No se pudo rechazar el lote.',
          confirmButtonText: 'Aceptar',
        });
        return;
      }
      const selector = this.selectorPeriodo?.nativeElement;
      if (!selector) {
        throw new Error('No se pudo actualizar la consulta del periodo.');
      }
      await this.buscar(selector);
      await Swal.fire({
        icon: 'success', title: 'Lote rechazado',
        text: `El lote # ${lote} fue rechazado correctamente.`, confirmButtonText: 'Aceptar',
      });
    } catch (error: unknown) {
      this.mostrarMensaje(error instanceof HttpErrorResponse && (error.status === 401 || error.redirected)
        ? 'Tu sesi\u00f3n termin\u00f3. Vuelve a iniciar sesi\u00f3n.'
        : `Ocurri\u00f3 un error al rechazar el lote ${lote}.`, true);
    }
  }

  columnasDetalle(): string[] {
    const columnas = [
      'Empleado', 'Nombre', 'Tienda', 'DivisionPersonal',
      'Fecha', 'CCNom', 'Excepcion', 'Monto', 'Motivo', 'Estatus',
    ];
    const lote = this.loteSeleccionado();
    const estatus = this.texto(
      typeof lote === 'object' && lote !== null && 'Estatus' in lote ? lote.Estatus : null,
    ).trim().toLocaleLowerCase('es-MX');
    if (estatus === 'inv\u00e1lido' || estatus === 'invalido') {
      columnas.push('Mensaje');
    }
    return columnas;
  }

  etiquetaDetalle(columna: string): string {
    switch (columna) {
      case 'NumeroFila': return 'N\u00famero de fila';
      case 'DivisionPersonal': return 'Divisi\u00f3n de personal';
      case 'CCNom': return 'CC de n\u00f3mina';
      case 'Excepcion': return 'Excepci\u00f3n';
      case 'FechaCreacion': return 'Fecha de creaci\u00f3n';
      default: return columna;
    }
  }

  mostrarValorDetalle(columna: string, valor: unknown): string {
    if (valor == null || valor === '') {
      return '';
    }
    if (columna === 'Monto' || columna === 'Excepcion') {
      const monto = Number(valor);
      return Number.isFinite(monto)
        ? '$' + monto.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
        : this.texto(valor);
    }
    if (columna === 'Fecha' || columna === 'FechaCreacion') {
      const original = this.texto(valor);
      const coincidencia = original.match(/^(\d{4})-(\d{2})-(\d{2})T?(.*)$/);
      if (coincidencia) {
        const hora = coincidencia[4] ? coincidencia[4].replace(/\.\d+$/, '') : '';
        return `${coincidencia[3]}/${coincidencia[2]}/${coincidencia[1]}` + (hora ? ' ' + hora : '');
      }
    }
    return this.texto(valor);
  }

  mostrarValorHistorial(campo: string, valor: unknown): string {
    if (valor == null || valor === '') {
      return '';
    }
    if (campo === 'TotalRegistros' || campo === 'MontoTotal') {
      const numero = Number(valor);
      if (!Number.isFinite(numero)) {
        return this.texto(valor);
      }
      const decimales = campo === 'MontoTotal' ? 2 : 0;
      return (campo === 'MontoTotal' ? '$' : '') + numero.toLocaleString('en-US', {
        minimumFractionDigits: decimales,
        maximumFractionDigits: decimales,
      });
    }
    return this.texto(valor);
  }

  mostrarDivisiones(valor: unknown, busqueda: string): string {
    const divisiones = this.texto(valor).split(',').map((item) => item.trim()).filter(Boolean);
    const visibles: string[] = [];
    let omitidas = false;
    divisiones.forEach((division, indice) => {
      const coincide = busqueda && division.toLocaleLowerCase('es-MX').includes(busqueda);
      if (indice < 3 || coincide) {
        if (omitidas) {
          visibles.push('\u2026');
        }
        visibles.push(division);
        omitidas = false;
      } else {
        omitidas = true;
      }
    });
    if (omitidas) {
      visibles.push('\u2026');
    }
    return visibles.join(', ');
  }

  renderizarInformacionLote(fila: FilaBonos | null | undefined): void {
    this.loteSeleccionado.set(fila || null);
    this.informacionLote.set({
      usuario: this.texto(fila?.['UsuarioCarga']) || '\u2014',
      periodo: this.periodo() ? this.periodo().replace(/^(\d{4})W(\d+)$/i, '$1 WEEK $2') : '\u2014',
      division: this.texto(fila?.['DivisionesPersonal']) || '\u2014',
      fechaCarga: this.texto(fila?.['FechaCarga']) || '\u2014',
      registros: this.texto(fila?.['TotalRegistros']) || '\u2014',
    });
    this.estatusLote.set(fila?.['Estatus'] ?? '\u2014');
    const mostrar = !!fila && this.esEstatusResuelto(fila['Estatus']);
    this.mostrarResolucion.set(mostrar);
    if (mostrar && fila) {
      const normalizado = this.texto(fila['Estatus']).toLocaleLowerCase('es-MX');
      this.resolucionLote.set({
        usuario: this.texto(fila['UsuarioEstatus']) || '\u2014',
        fecha: this.texto(fila['FechaEstatus']) || '\u2014',
        comentarios: this.texto(fila['Comentarios']) || 'Sin comentarios.',
        rechazado: normalizado === '4' || normalizado.includes('rechaz'),
      });
    }
  }

  esEstatusResuelto(valor: unknown): boolean {
    const normalizado = this.texto(valor).trim().toLocaleLowerCase('es-MX');
    return normalizado === '3' || normalizado === '4' ||
      normalizado.includes('autoriz') || normalizado.includes('rechaz');
  }

  etiquetaEstatus(valor: unknown): { texto: string; icono: IconoEstatus | null; color: ColorEstatus | null } {
    const texto = this.texto(valor);
    const normalizado = texto.trim().toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '');
    switch (normalizado) {
      case 'cargando': return { texto, icono: 'cargando', color: null };
      case 'cargado': return { texto, icono: 'cargado', color: null };
      case 'autorizado': return { texto, icono: 'autorizado', color: 'success' };
      case 'rechazado': return { texto, icono: 'rechazado', color: 'danger' };
      case 'invalido': return { texto, icono: 'invalido', color: 'warning' };
      default: return { texto, icono: null, color: null };
    }
  }

  filas(payload: unknown): unknown[] {
    if (typeof payload !== 'object' || payload === null || !('d' in payload) || !Array.isArray(payload.d)) {
      throw new Error('La respuesta de la consulta no tiene el formato esperado.');
    }
    return payload.d;
  }

  async consultar(action: string, parameters: Record<string, string>): Promise<unknown[]> {
    let response;
    try {
      response = await firstValueFrom(this.autorizacion.consultar(action, parameters));
    } catch (error: unknown) {
      if (error instanceof HttpErrorResponse) {
        if (error.status === 401 || error.redirected) {
          throw new Error('Tu sesi\u00f3n termin\u00f3. Vuelve a iniciar sesi\u00f3n.');
        }
        throw new Error('No se pudo completar la consulta. Intenta nuevamente.');
      }
      throw error;
    }
    if (response.redirected) {
      throw new Error('Tu sesi\u00f3n termin\u00f3. Vuelve a iniciar sesi\u00f3n.');
    }
    return this.filas(response.body);
  }

  mostrarMensaje(texto: string, error: boolean): void {
    this.mensaje.set(texto);
    this.mensajeEsError.set(error);
  }

  ngOnInit(): void {
    this.limpiarHistorial();
    this.autorizacion.checkAccess()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (response) => {
          if (!response || typeof response.tienePermiso !== 'boolean') {
            this.errorAcceso.set('No se pudo verificar el acceso a Autorizaci\u00f3n de Bonos de Transporte. Intente nuevamente.');
            return;
          }
          this.sinPermisos.set(!response.tienePermiso);
          this.tienePermiso.set(response.tienePermiso);
          if (response.tienePermiso) {
            this.cargarPeriodos();
          }
        },
        error: (error: HttpErrorResponse) => {
          if (error.status === 401) {
            void this.router.navigateByUrl('/login');
          } else {
            this.errorAcceso.set('No se pudo verificar el acceso a Autorizaci\u00f3n de Bonos de Transporte. Intente nuevamente.');
          }
        },
      });
  }

  private cargarPeriodos(): void {
    this.periodosCargando.set(true);
    this.bonosTransporte.checkAccess()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (response) => {
          if (!response || typeof response.model !== 'string' || !response.model.trim()) {
            this.periodosCargando.set(false);
            this.errorPeriodos.set('No se pudo obtener el modelo de la sesi\u00f3n.');
            this.avisarSinPeriodos();
            return;
          }
          this.shared.loadPeriods(response.model)
            .pipe(takeUntilDestroyed(this.destroyRef))
            .subscribe({
              next: (periodos) => {
                this.periodos.set(periodos ?? []);
                this.periodosCargando.set(false);
                if (!this.periodos().length) {
                  this.avisarSinPeriodos();
                }
              },
              error: (error: HttpErrorResponse) => this.errorCargaPeriodos(error),
            });
        },
        error: (error: HttpErrorResponse) => this.errorCargaPeriodos(error),
      });
  }

  private errorCargaPeriodos(error: HttpErrorResponse): void {
    this.periodosCargando.set(false);
    if (error.status === 401) {
      void this.router.navigateByUrl('/login');
    } else {
      this.errorPeriodos.set('No se pudieron cargar los periodos. Intente nuevamente m\u00e1s tarde.');
      this.avisarSinPeriodos();
    }
  }

  private avisarSinPeriodos(): void {
    this.mostrarMensaje('No hay periodos disponibles. Recarga la p\u00e1gina para volver a intentarlo.', true);
  }
}

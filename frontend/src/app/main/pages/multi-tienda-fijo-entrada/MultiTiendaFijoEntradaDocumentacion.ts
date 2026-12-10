import { Component, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';

@Component({
  selector: 'app-guia-fijo-entrada',
  imports: [RouterLink],
  templateUrl: './MultiTiendaFijoEntradaDocumentacion.html',
  styleUrl: './MultiTiendaFijoEntradaDocumentacion.css',
})
export class MultiTiendaFijoEntradaDocumentacion {
  readonly fragmento = toSignal(inject(ActivatedRoute).fragment);
  readonly secciones = [
    ['modulo', 'Módulo MultiTienda Fijo Entrada'], ['objetivo', 'Objetivo'], ['acceso', 'Acceso y Uso'],
    ['plantilla', 'Plantilla'], ['descarga', 'Descarga'], ['archivo', 'Archivo'],
    ['carga', 'Carga'], ['validaciones', 'Validaciones del archivo'],
  ] as const;
  readonly avisoVisible = signal(true);
  readonly avisoCargaVisible = signal(true);
}

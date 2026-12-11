import { Component, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';

@Component({
  selector: 'app-guia-enfoque',
  templateUrl: './EnfoqueDocumentacion.html',
  imports: [RouterLink],
  styleUrl: './EnfoqueDocumentacion.css',
})
export class EnfoqueDocumentacion {
  private readonly ruta = inject(ActivatedRoute);
  readonly fragmento = toSignal(this.ruta.fragment);
  readonly modulo: string = this.ruta.snapshot.data['guia'];
  readonly entrada = this.modulo === 'MTTVEntradaEnfoque';
  readonly nombre = this.entrada ? 'Entrada Enfoque' : 'Enfoque';
  readonly validaciones = this.entrada ? 'Validaciones de Archivo' : 'Validaciones del archivo';
  readonly secciones = [
    ['modulo', `Módulo ${this.nombre}`], ['objetivo', 'Objetivo'], ['acceso', 'Acceso y Uso'],
    ['plantilla', 'Plantilla'], ['descarga', 'Descarga'], ['archivo', 'Archivo'],
    ['carga', 'Carga'], ['validaciones', this.validaciones],
  ] as const;
  readonly avisoVisible = signal(true);
  readonly avisoCargaVisible = signal(true);
}

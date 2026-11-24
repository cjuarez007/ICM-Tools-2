import { Component } from '@angular/core';

@Component({
  selector: 'app-bonos-transporte',
  standalone: false,
  styleUrl: './bonos-transporte.css',
  templateUrl: './bonos-transporte.html',
})
export class BonosTransporte {
  readonly etiquetaSociedad = 'Sociedad';
  readonly etiquetaDivision = 'División de Personal';
  readonly etiquetaArchivo = 'Archivo de Bonos de Transporte';
  readonly etiquetaTercerFiltro = 'Periodo';
  readonly tercerFiltroOpciones = [];
}

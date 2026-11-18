import { Component } from '@angular/core';

@Component({
  selector: 'app-exceptions-upload',
  standalone: false,
  styleUrl: './exceptions-upload.css',
  templateUrl: './exceptions-upload.html',
})
export class ExceptionsUpload {
  readonly etiquetaSociedad = 'Sociedad';
  readonly etiquetaDivision = 'División de Personal';
  readonly etiquetaArchivo = 'Archivo de Excepciones';
  readonly etiquetaTercerFiltro = 'Periodo';
  readonly tercerFiltroOpciones = [];
}

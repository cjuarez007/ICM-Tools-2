import { Component } from '@angular/core';

@Component({
  selector: 'app-import-metas',
  standalone: false,
  styleUrl: './import-metas.css',
  templateUrl: './import-metas.html',
})
export class ImportMetas {  
  readonly etiquetaSociedad = 'Sociedad';
  readonly etiquetaDivision = 'División de Personal';
  readonly etiquetaArchivo = 'Archivo de Import Metas';
}

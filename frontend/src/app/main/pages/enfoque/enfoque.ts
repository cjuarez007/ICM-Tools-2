import { Component } from '@angular/core';

@Component({
  selector: 'app-enfoque',
  standalone: false,
  styleUrl: './enfoque.css',
  templateUrl: './enfoque.html',
})
export class Enfoque {
  importacionPendiente = false;

  mostrarImportacionPendiente(): void {
    this.importacionPendiente = true;
  }
}

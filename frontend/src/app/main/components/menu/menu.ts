import { Component, input, output } from '@angular/core';

export interface AccionNavegacionMenu {
  etiqueta: string;
  ruta: string;
  icono: string;
}

@Component({
  selector: 'component-menu',
  standalone: false,
  styleUrl: './menu.css',
  templateUrl: './menu.html',
})
export class Menu {
  readonly titulo = input('Empleados Lideres');
  readonly abierto = input(false);
  readonly accionesVisibles = input(true);
  readonly accionesNavegacion = input<readonly AccionNavegacionMenu[]>([]);
  readonly menuClick = output<void>();
  readonly cargaClick = output<void>();
  readonly documentacionClick = output<void>();
}

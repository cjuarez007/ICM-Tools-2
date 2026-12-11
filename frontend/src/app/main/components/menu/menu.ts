import { Component, input, output } from '@angular/core';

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
  readonly autorizacionVisible = input(false);
  readonly cargaActiva = input(true);
  readonly autorizacionActiva = input(false);
  readonly menuClick = output<void>();
  readonly cargaClick = output<void>();
  readonly autorizacionClick = output<void>();
  readonly documentacionClick = output<void>();
}

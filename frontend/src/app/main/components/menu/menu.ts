import { Component, input, output } from '@angular/core';

@Component({
<<<<<<< HEAD
  selector: 'app-menu',
=======
  selector: 'component-menu',
>>>>>>> origin/main
  standalone: false,
  styleUrl: './menu.css',
  templateUrl: './menu.html',
})
export class Menu {
  readonly titulo = input('Empleados Lideres');
  readonly abierto = input(false);
  readonly accionesVisibles = input(true);
  readonly menuClick = output<void>();
  readonly cargaClick = output<void>();
  readonly documentacionClick = output<void>();
}

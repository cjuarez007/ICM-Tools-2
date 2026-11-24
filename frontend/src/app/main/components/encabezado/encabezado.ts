import { Component, input, output, signal } from '@angular/core';

@Component({
<<<<<<< HEAD
  selector: 'app-encabezado',
=======
  selector: 'component-encabezado',
>>>>>>> origin/main
  standalone: false,
  styleUrl: './encabezado.css',
  templateUrl: './encabezado.html',
})
export class Encabezado {
  readonly titulo = input('ICM Tools');
  readonly correo = input('generico@oxxo.com');
  readonly entornos = ['DEBUG', 'FEMCO', 'FEMCOVS', 'FEMCOEP'];
  readonly entornoSeleccionado = signal(this.entornos[0]);
  readonly entornoChange = output<string>();
  readonly usuarioClick = output<void>();

  seleccionarEntorno(entorno: string): void {
    this.entornoSeleccionado.set(entorno);
    this.entornoChange.emit(entorno);
  }
}

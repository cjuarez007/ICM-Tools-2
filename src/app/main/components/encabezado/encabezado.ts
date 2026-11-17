import { Component, input, output } from '@angular/core';

@Component({
  selector: 'app-encabezado',
  standalone: false,
  styleUrl: './encabezado.css',
  templateUrl: './encabezado.html',
})
export class Encabezado {
  readonly titulo = input('ICM Tools');
  readonly entorno = input('DEBUG');
  readonly correo = input('generico@oxxo.com');
  readonly entornoClick = output<void>();
  readonly usuarioClick = output<void>();
}

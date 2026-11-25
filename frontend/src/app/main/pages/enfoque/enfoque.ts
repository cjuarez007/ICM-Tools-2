import { Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { of, switchMap } from 'rxjs';
import { SharedService } from '../../../shared/shared.service';

@Component({
  selector: 'app-enfoque',
  standalone: false,
  styleUrl: './enfoque.css',
  templateUrl: './enfoque.html',
})
export class Enfoque {
  private readonly shared = inject(SharedService);
  private readonly destroyRef = inject(DestroyRef);

  readonly cargando = signal(false);
  readonly mensaje = signal('');
  readonly error = signal(false);
  readonly detalles = signal('');

  limpiarResultado(): void {
    this.mensaje.set('');
    this.detalles.set('');
    this.error.set(false);
  }

  subirArchivo(archivo: File): void {
    if (this.cargando()) {
      return;
    }

    this.cargando.set(true);
    this.limpiarResultado();
    const extension = archivo.name.substring(archivo.name.lastIndexOf('.')).toLowerCase();
    const file = { FileType: 'Enfoque', Extension: extension };
    this.shared.uploadFile(archivo, 'Enfoque')
      .pipe(
        switchMap((respuesta) =>
          respuesta.d === true ? this.shared.checkFileExists(file) : of(respuesta),
        ),
        switchMap((respuesta) =>
          respuesta.d === true
            ? this.shared.validateExcel({
                ...file,
                columns: ['IDStore', 'Date', 'Value'],
                types: ['String', 'Date', 'String'],
                nulleable_columns: [],
                LogPage: 'Enfoque',
                LogType: 'Validar',
                LogBody: '',
              })
            : of(respuesta),
        ),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (respuesta) => {
          this.cargando.set(false);
          if (respuesta.d === true) {
            this.mensaje.set('Archivo subido y validado correctamente. La importación a la base de datos aún está pendiente.');
          } else {
            this.error.set(true);
            this.mensaje.set(respuesta.m || 'No se pudo validar el archivo.');
            if (typeof respuesta.d === 'string') {
              this.detalles.set(respuesta.d);
            }
          }
        },
        error: () => {
          this.cargando.set(false);
          this.error.set(true);
          this.mensaje.set('No se pudo subir o validar el archivo. Verifica que el backend esté disponible.');
        },
      });
  }
}

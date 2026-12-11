import { Component, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import type { PeriodOption } from '../../../shared/shared.models';
import { CierreVirtualService } from './cierre-virtual.service';

export interface PorcentajeCierre {
  porcSi: string;
  porcNo: string;
}

/** Porcentaje de cierre a partir del cual la fila se pinta en verde (legado: >= 90%). */
const UMBRAL_PORCENTAJE = 90;

@Component({
  selector: 'app-cierre-virtual',
  standalone: false,
  styleUrl: './cierre-virtual.css',
  templateUrl: './cierre-virtual.html',
  providers: [CierreVirtualService],
})
export class CierreVirtual implements OnInit {
  private readonly cierreVirtual = inject(CierreVirtualService);
  private readonly destroyRef = inject(DestroyRef);

  readonly periodos = signal<PeriodOption[]>([]);
  readonly errorPeriodos = signal('');
  readonly periodo = signal('');
  readonly porcentajes = signal<PorcentajeCierre[]>([]);
  readonly statusImportacion = signal('');
  readonly avanceDocumentos = signal('');

  ngOnInit(): void {
    this.cargarPeriodos();
  }

  cargarPeriodos(): void {
    this.cierreVirtual.cargarPeriodos()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: respuesta => this.periodos.set((respuesta ?? []).map(p => ({ value: p.periodId, label: p.periodName }))),
        error: () => this.errorPeriodos.set('No se pudieron cargar los periodos.'),
      });
  }

  iniciarConsulta(): void {
    alert('Iniciar Consulta: pendiente de implementar.');
  }

  porcentajeAlcanzado(porcentaje: PorcentajeCierre): boolean {
    return Number.parseFloat(porcentaje.porcSi.replace('%', '')) >= UMBRAL_PORCENTAJE;
  }
}

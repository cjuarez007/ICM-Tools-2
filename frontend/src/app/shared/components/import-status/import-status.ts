import { Component, inject, Input } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { SharedService } from '../../shared.service';

@Component({
  selector: 'component-import-status',
  standalone: false,
  templateUrl: './import-status.html',
  styleUrl: './import-status.css',
})
export class ImportStatus {
  @Input() mostrarProgreso = true;
  readonly formState = toSignal(inject(SharedService).formState$, { requireSync: true });
}

import { ChangeDetectorRef, Component, inject } from '@angular/core';
import { FormStatus } from '../shared.models';

@Component({
  selector: 'app-loading-bar',
  standalone: true,
  template: `
    @if (visible) {
      <div class="loading-track">
        <div
          class="loading-bar"
          [class.loading-bar--error]="error"
          [class.loading-bar--animated]="animated"
          role="progressbar"
          aria-label="Progreso de importación"
          aria-valuemin="0"
          aria-valuemax="100"
          [attr.aria-valuenow]="value"
          [style.width.%]="value"
        >{{ status }} {{ value }}%</div>
      </div>
    }
  `,
  styles: [`
    .loading-track {
      width: 100%;
      background: #e9ecef;
      border-radius: 0.25rem;
    }
    .loading-bar {
      box-sizing: border-box;
      min-height: 1.5rem;
      background: #287c39;
      color: white;
      font-size: 11px;
      line-height: 1.5rem;
      text-align: center;
      white-space: nowrap;
    }
    .loading-bar--error {
      background: #c62828;
    }
    .loading-bar--animated {
      background-image: linear-gradient(45deg, #ffffff30 25%, transparent 25%,
        transparent 50%, #ffffff30 50%, #ffffff30 75%, transparent 75%);
      background-size: 1rem 1rem;
      animation: progress-stripes 1s linear infinite;
    }
    @keyframes progress-stripes {
      to { background-position: 1rem 0; }
    }
    @media (prefers-reduced-motion: reduce) {
      .loading-bar--animated { animation: none; }
    }
  `],
})
export class LoadingBar {
  private readonly changeDetector = inject(ChangeDetectorRef);
  status = '';
  value = 0;
  visible = false;
  error = false;
  animated = false;

  setLoadingBar(status: string, loadingValue: number): void {
    if (!Number.isFinite(loadingValue) || loadingValue < 0 || loadingValue > 100) {
      throw new RangeError('El progreso debe estar entre 0 y 100.');
    }
    this.status = status;
    this.value = loadingValue;
    this.visible = true;
    this.changeDetector.markForCheck();
  }

  setFormStatus(status: FormStatus): void {
    switch (status) {
      case 'newfile':
        this.visible = false;
        break;
      case 'processing':
        this.visible = true;
        this.error = false;
        this.animated = true;
        break;
      case 'error':
        this.error = true;
        this.animated = false;
        break;
      case 'success':
      case 'partial':
        this.animated = false;
        break;
      case 'fail':
        break;
    }
    this.changeDetector.markForCheck();
  }
}

import { TestBed } from '@angular/core/testing';
import { LoadingBar } from './loading-bar';

describe('LoadingBar', () => {
  it('updates the visible text, width and accessible progress value', () => {
    const fixture = TestBed.createComponent(LoadingBar);
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[role=progressbar]')).toBeNull();

    fixture.componentInstance.setLoadingBar('Insertando datos...', 75);
    fixture.detectChanges();
    const bar: HTMLElement = fixture.nativeElement.querySelector('[role=progressbar]');
    expect(bar.getAttribute('aria-valuenow')).toBe('75');
    expect(bar.style.width).toBe('75%');
    expect(bar.textContent?.trim()).toBe('Insertando datos... 75%');

    fixture.componentInstance.setLoadingBar('Completado', 100);
    fixture.detectChanges();
    expect(bar.getAttribute('aria-valuenow')).toBe('100');
    expect(bar.style.width).toBe('100%');
    expect(bar.textContent?.trim()).toBe('Completado 100%');
  });

  it('rejects invalid progress without changing the existing state', () => {
    const fixture = TestBed.createComponent(LoadingBar);
    fixture.componentInstance.setLoadingBar('Validando', 25);
    for (const value of [-1, 101, NaN, Infinity]) {
      expect(() => fixture.componentInstance.setLoadingBar('Error', value)).toThrow(RangeError);
    }
    expect(fixture.componentInstance.status).toBe('Validando');
    expect(fixture.componentInstance.value).toBe(25);
  });
});

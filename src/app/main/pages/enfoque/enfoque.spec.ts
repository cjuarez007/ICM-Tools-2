import { TestBed } from '@angular/core/testing';
import { provideNoopAnimations } from '@angular/platform-browser/animations';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { MainModule } from '../../main-module';

describe('Enfoque', () => {
  it('enables import only for a valid file and reports the pending integration', async () => {
    await TestBed.configureTestingModule({
      imports: [MainModule],
      providers: [provideRouter([]), provideNoopAnimations()],
    }).compileComponents();

    const harness = await RouterTestingHarness.create('/Enfoque');
    const root = harness.routeNativeElement!;
    const input = root.querySelector<HTMLInputElement>('input[type="file"]')!;
    const button = root.querySelector<HTMLButtonElement>('.import-button')!;
    expect(button.disabled).toBe(true);

    Object.defineProperty(input, 'files', {
      configurable: true,
      value: { item: () => new File(['IDStore,Date,Value'], 'enfoque.csv', { type: 'text/csv' }) },
    });
    input.dispatchEvent(new Event('change'));
    harness.detectChanges();
    expect(button.disabled).toBe(false);

    button.click();
    harness.detectChanges();
    expect(root.textContent).toContain('La importación de Enfoque aún no está disponible.');

    Object.defineProperty(input, 'files', {
      configurable: true,
      value: { item: () => new File(['contenido'], 'enfoque.txt') },
    });
    input.dispatchEvent(new Event('change'));
    harness.detectChanges();
    expect(button.disabled).toBe(true);
    expect(root.textContent).toContain('Solo se permiten archivos CSV o XLSX.');
    expect(root.textContent).not.toContain('La importación de Enfoque aún no está disponible.');
  });
});

import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MainModule } from '../../main-module';
import { Encabezado } from './encabezado';

describe('Encabezado', () => {
  let component: Encabezado;
  let fixture: ComponentFixture<Encabezado>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [MainModule],
    }).compileComponents();

    fixture = TestBed.createComponent(Encabezado);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('should render configurable header details', async () => {
    fixture.componentRef.setInput('titulo', 'ICM');
    fixture.componentRef.setInput('correo', 'usuario@example.com');
    await fixture.whenStable();

    const header: HTMLElement = fixture.nativeElement;
    expect(header.querySelector('.encabezado__titulo')?.textContent).toBe('ICM');
    expect(header.textContent).toContain('DEBUG');
    expect(header.textContent).toContain('usuario@example.com');
    expect(header.querySelector('button')?.getAttribute('aria-label')).toBe(
      'Seleccionar entorno. Entorno actual: DEBUG',
    );
  });

  it('should show the environment options and select one from the dropdown', async () => {
    const selections: string[] = [];
    component.entornoChange.subscribe((entorno) => selections.push(entorno));
    const header: HTMLElement = fixture.nativeElement;

    header.querySelector<HTMLButtonElement>('.encabezado__entorno')?.click();
    await fixture.whenStable();

    const options = Array.from(
      document.querySelectorAll<HTMLButtonElement>('.mat-mdc-menu-panel button'),
    );
    expect(options.map((option) => option.textContent?.trim())).toEqual([
      'DEBUG',
      'FEMCO',
      'FEMCOVS',
      'FEMCOEP',
    ]);

    options[2].click();
    await fixture.whenStable();

    expect(selections).toEqual(['FEMCOVS']);
    expect(component.entornoSeleccionado()).toBe('FEMCOVS');
    expect(header.textContent).toContain('FEMCOVS');
  });

  it('should emit the action for the user button', () => {
    let usuarioClicks = 0;
    component.usuarioClick.subscribe(() => usuarioClicks++);
    const header: HTMLElement = fixture.nativeElement;

    header.querySelector<HTMLButtonElement>('.encabezado__usuario')?.click();
    expect(usuarioClicks).toBe(1);
  });
});

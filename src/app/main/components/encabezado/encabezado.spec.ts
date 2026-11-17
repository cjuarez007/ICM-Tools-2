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
    fixture.componentRef.setInput('entorno', 'QA');
    fixture.componentRef.setInput('correo', 'usuario@example.com');
    await fixture.whenStable();

    const header: HTMLElement = fixture.nativeElement;
    expect(header.querySelector('.encabezado__titulo')?.textContent).toBe('ICM');
    expect(header.textContent).toContain('QA');
    expect(header.textContent).toContain('usuario@example.com');
    expect(header.querySelector('button')?.getAttribute('aria-label')).toBe(
      'Opciones del entorno QA',
    );
  });

  it('should emit the action for each header button', () => {
    let entornoClicks = 0;
    let usuarioClicks = 0;
    component.entornoClick.subscribe(() => entornoClicks++);
    component.usuarioClick.subscribe(() => usuarioClicks++);
    const header: HTMLElement = fixture.nativeElement;
    const buttons = header.querySelectorAll('button');

    buttons[0].click();
    expect(entornoClicks).toBe(1);
    expect(usuarioClicks).toBe(0);

    buttons[1].click();
    expect(entornoClicks).toBe(1);
    expect(usuarioClicks).toBe(1);
  });
});

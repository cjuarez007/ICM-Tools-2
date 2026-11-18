import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MainModule } from '../../main-module';
import { Menu } from './menu';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { provideNoopAnimations } from '@angular/platform-browser/animations';

describe('Menu', () => {
  let fixture: ComponentFixture<Menu>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [MainModule],
      providers: [provideRouter([]), provideNoopAnimations()],
    }).compileComponents();

    fixture = TestBed.createComponent(Menu);
    await fixture.whenStable();
  });

  it('should render the toolbar with a configurable title', async () => {
    fixture.componentRef.setInput('titulo', 'Empleados Activos');
    await fixture.whenStable();

    const menu: HTMLElement = fixture.nativeElement;
    expect(menu.querySelector('.menu__titulo')?.textContent).toBe('Empleados Activos');
    expect(menu.textContent).toContain('Carga');
    expect(menu.textContent).toContain('Documentaci\u00f3n');
    expect(menu.querySelector<HTMLImageElement>('.menu__marca')?.alt).toBe('OXXO');
  });

  it('should emit the corresponding action for each button', () => {
    const actions: string[] = [];
    fixture.componentInstance.menuClick.subscribe(() => actions.push('menu'));
    fixture.componentInstance.cargaClick.subscribe(() => actions.push('carga'));
    fixture.componentInstance.documentacionClick.subscribe(() => actions.push('documentacion'));
    const menu: HTMLElement = fixture.nativeElement;

    menu.querySelector<HTMLButtonElement>('[aria-label="Abrir menu"]')!.click();
    menu.querySelector<HTMLButtonElement>('[aria-label="Carga"]')!.click();
    menu.querySelector<HTMLButtonElement>('[aria-label="Documentacion"]')!.click();

    expect(actions).toEqual(['menu', 'carga', 'documentacion']);
  });

  it('should toggle the sidebar, navigate and keep navigation available', async () => {
    fixture.destroy();
    const harness = await RouterTestingHarness.create('/home');
    const root = harness.routeNativeElement!;
    const toggle = root.querySelector<HTMLButtonElement>('.menu__alternar')!;
    expect(root.querySelector('[aria-label="Carga"]')).toBeNull();
    expect(root.querySelector('[aria-label="Documentacion"]')).toBeNull();
    await expect.poll(() => toggle.getAttribute('aria-expanded')).toBe('true');
    toggle.click();
    await harness.fixture.whenStable();
    await expect.poll(() => toggle.getAttribute('aria-expanded')).toBe('false');
    toggle.click();
    await harness.fixture.whenStable();
    await expect.poll(() => toggle.getAttribute('aria-expanded')).toBe('true');

    const links = Array.from(
      root.querySelectorAll<HTMLAnchorElement>('.modulos__enlace'),
    );
    const routes = TestBed.inject(Router).config[0].children!.filter((route) => route.component);
    expect(links.map((link) => link.getAttribute('href'))).toEqual(
      routes.map((route) => `/${route.path}`),
    );
    expect(links.find((link) => link.getAttribute('href') === '/home')?.getAttribute(
      'aria-current',
    )).toBe('page');

    links.find((link) => link.getAttribute('href') === '/EmpleadosLideres')!.click();
    await harness.fixture.whenStable();
    harness.detectChanges();

    expect(TestBed.inject(Router).url).toBe('/EmpleadosLideres');
    expect(root.textContent).toContain('empleados-lideres works!');
    expect(root.querySelector('.menu__titulo')?.textContent).toBe('Empleados Lideres');
    expect(root.querySelector('[aria-label="Carga"]')).not.toBeNull();
    expect(root.querySelector('[aria-label="Documentacion"]')).not.toBeNull();
    expect(root.querySelector('app-encabezado')).not.toBeNull();
    expect(toggle.getAttribute('aria-expanded')).toBe('true');
    expect(links.find((link) => link.getAttribute('href') === '/EmpleadosLideres')?.getAttribute(
      'aria-current',
    )).toBe('page');

    root.querySelector<HTMLAnchorElement>('.modulos__enlace[href="/home"]')!.click();
    await harness.fixture.whenStable();
    harness.detectChanges();

    expect(TestBed.inject(Router).url).toBe('/home');
    expect(root.querySelector('.menu__titulo')?.textContent).toBe('Home');
    expect(root.querySelector('[aria-label="Carga"]')).toBeNull();
    expect(root.querySelector('[aria-label="Documentacion"]')).toBeNull();
  });

  it('should group routes, expand the active group and navigate between groups', async () => {
    fixture.destroy();
    const harness = await RouterTestingHarness.create('/MTTVEntradaVentas');
    await harness.fixture.whenStable();
    const root = harness.routeNativeElement!;
    const groups = Array.from(root.querySelectorAll<HTMLDetailsElement>('.modulos__grupo'));

    expect(groups.map((group) => ({
      title: group.querySelector('summary')?.textContent?.trim(),
      routes: Array.from(group.querySelectorAll('a')).map((link) => link.getAttribute('href')),
    }))).toEqual([
      {
        title: 'MultiTienda Variable',
        routes: ['/MTTVEntradaEnfoque', '/MTTVEntradaVentas', '/MTTVEntrada'],
      },
      {
        title: 'Categor\u00eda',
        routes: ['/EmpleadosActivos', '/MontoDistribuibleCategoria', '/VentaMonto',
          '/VentaUnidadesCategoria', '/PorcentajeVenta'],
      },
      {
        title: 'Incentivo Cerveza',
        routes: ['/ConfiguracionDistribuciones', '/ConfigSalesPercentageCarga',
          '/HistEmpleadosActivos'],
      },
      { title: 'Venta Sugerida', routes: ['/ImportMetas', '/ImportVentas'] },
    ]);
    expect(groups.map((group) => group.open)).toEqual([true, false, false, false]);
    expect(root.querySelector('a[href="/MTTVEntradaVentas"]')?.textContent?.trim()).toBe(
      '1.2 Entrada Ventas',
    );

    groups[0].querySelector('summary')!.click();
    expect(groups[0].open).toBe(false);
    groups[0].querySelector('summary')!.click();
    expect(groups[0].open).toBe(true);

    groups[1].querySelector('summary')!.click();
    groups[1].querySelector<HTMLAnchorElement>('a[href="/VentaMonto"]')!.click();
    await harness.fixture.whenStable();
    harness.detectChanges();

    expect(TestBed.inject(Router).url).toBe('/VentaMonto');
    expect(root.querySelector('.menu__titulo')?.textContent).toBe('Venta Monto');
    expect(root.querySelector('a[aria-current="page"]')?.getAttribute('href')).toBe('/VentaMonto');
    expect(groups[1].open).toBe(true);
  });
});

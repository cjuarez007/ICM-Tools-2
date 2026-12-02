import { TestBed } from '@angular/core/testing';
import type { Api } from 'datatables.net';
import { SuccessTableService } from './success-table.service';

describe('SuccessTableService', () => {
  let service: SuccessTableService;
  let container: HTMLDivElement;
  let table: HTMLTableElement;
  let api: Api | undefined;

  beforeEach(() => {
    TestBed.configureTestingModule({});
    service = TestBed.inject(SuccessTableService);
    container = document.createElement('div');
    container.innerHTML = '<table><thead><tr><th>Resultado</th></tr></thead><tbody></tbody></table>';
    table = container.querySelector('table')!;
    const body = table.tBodies[0];
    for (let i = 1; i <= 15; i++) {
      body.insertRow().insertCell().textContent = `Registro ${i}`;
    }
    document.body.appendChild(container);
  });

  afterEach(() => {
    api?.destroy();
    container.remove();
  });

  it.each(['activateSuccess', 'activateTable'] as const)(
    '%s initializes a responsive table with Spanish labels and exports all pages', async (method) => {
      api = await service[method](table);

      expect(api.page.info().pages).toBe(2);
      expect(container.textContent).toContain('Mostrando de 1 a 10 de 15 registros');
      expect(container.textContent).toContain('Buscar');
      expect(container.textContent).toContain('Copiar');
      expect(container.textContent).toContain('Exportar');
      expect(api.buttons.exportData({ modifier: { page: 'all' } }).body).toHaveLength(15);
      api.search('Registro 15').draw();
      expect(api.page.info().recordsDisplay).toBe(1);
      expect(api.buttons.exportData({ modifier: { page: 'all' } }).body).toEqual([['Registro 15']]);
    },
  );

  it('reinitializes without duplicating controls', async () => {
    api = await service.activateTable(table);
    api = await service.activateSuccess(table);
    expect(container.querySelectorAll('.dt-container')).toHaveLength(1);
    expect(container.querySelectorAll('.dt-button')).toHaveLength(2);
    expect(api.page.info().recordsTotal).toBe(15);
  });

  it('initializes the error table format returned by file validation', async () => {
    table.innerHTML = '<tbody><tr><td>Formato incorrecto</td><td>Descripción</td></tr></tbody>';
    api = await service.activateTable(table);
    expect(api.page.info().recordsTotal).toBe(1);
    expect(api.buttons.exportData().header).toEqual(['Problema', 'Detalles']);
    expect(api.buttons.exportData().body).toEqual([['Formato incorrecto', 'Descripción']]);
  });

  it('rejects a table without headers or rows', async () => {
    table.innerHTML = '<tbody></tbody>';
    await expect(service.activateTable(table)).rejects.toThrow('La tabla debe tener encabezados');
  });

  it.each(['activateSuccess', 'activateTable'] as const)('%s copies rows from every page', async (method) => {
    api = await service[method](table);
    let copied = '';
    Object.defineProperty(document, 'queryCommandSupported', { configurable: true, value: () => true });
    Object.defineProperty(document, 'execCommand', {
      configurable: true,
      value: () => {
        copied = container.querySelector('textarea')?.value ?? '';
        return true;
      },
    });
    try {
      api.button('.buttons-copy').trigger();
      await vi.waitFor(() => expect(copied).toContain('Registro 1'));
      expect(copied).toContain('Registro 15');
    } finally {
      Reflect.deleteProperty(document, 'queryCommandSupported');
      Reflect.deleteProperty(document, 'execCommand');
    }
  });

  it.each([
    ['activateSuccess', 'Respuesta ICMTools.xlsx'],
    ['activateTable', 'Errores en carga de xlsx.xlsx'],
  ] as const)('%s generates an Excel file with all pages and the expected name', async (method, filename) => {
    api = await service[method](table);
    const { default: DataTable } = await import('datatables.net-buttons-dt');
    const save = vi.spyOn(DataTable, 'fileSave').mockImplementation(() => {});
    try {
      api.button('.buttons-excel').trigger();
      await vi.waitFor(() => expect(save).toHaveBeenCalledOnce());
      const blob = save.mock.calls[0][0];
      expect(blob).toBeInstanceOf(Blob);
      expect(save.mock.calls[0][1]).toBe(filename);
      if (!(blob instanceof Blob)) {
        throw new Error('La exportación no generó un archivo.');
      }
      const bytes = await new Promise<ArrayBuffer>((resolve, reject) => {
        const reader = new FileReader();
        reader.onload = () => {
          if (reader.result instanceof ArrayBuffer) {
            resolve(reader.result);
          } else {
            reject(new Error('No se pudo leer el archivo exportado.'));
          }
        };
        reader.onerror = () => reject(reader.error);
        reader.readAsArrayBuffer(blob);
      });
      const { default: JSZip } = await import('jszip');
      const zip = await JSZip.loadAsync(bytes);
      const sheet = zip.file('xl/worksheets/sheet1.xml');
      if (!sheet) {
        throw new Error('El archivo exportado no contiene la hoja esperada.');
      }
      const xml = await sheet.async('string');
      expect(xml).toContain('Registro 1');
      expect(xml).toContain('Registro 15');
    } finally {
      save.mockRestore();
    }
  });

  it('keeps instances isolated for different tables', async () => {
    const second = table.cloneNode(true) as HTMLTableElement;
    container.appendChild(second);
    api = await service.activateSuccess(table);
    const other = await service.activateSuccess(second);
    try {
      api.search('Registro 15').draw();
      expect(other.page.info().recordsDisplay).toBe(15);
    } finally {
      other.destroy();
    }
  });
});

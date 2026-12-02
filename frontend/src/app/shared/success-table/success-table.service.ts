import { Injectable } from '@angular/core';
import type { Api } from 'datatables.net';

/**
 * Configura una tabla de respuesta ya renderizada por la pantalla.
 */
@Injectable({ providedIn: 'root' })
export class SuccessTableService {
  activateSuccess(table: HTMLTableElement): Promise<Api> {
    return this.activate(table, 'Respuesta ICMTools');
  }

  activateTable(table: HTMLTableElement): Promise<Api> {
    return this.activate(table, 'Errores en carga de xlsx');
  }

  activateReport(table: HTMLTableElement, filename: string, success: boolean, current: () => boolean) {
    return this.activate(table, filename, { success, current });
  }

  private activate(table: HTMLTableElement, filename: string): Promise<Api>;
  private activate(table: HTMLTableElement, filename: string, report: { success: boolean; current: () => boolean }): Promise<Api | undefined>;
  private async activate(table: HTMLTableElement, filename: string, report?: { success: boolean; current: () => boolean }): Promise<Api | undefined> {
    const [{ default: DataTable }, , { default: JSZip }] = await Promise.all([
      import('datatables.net-buttons-dt'),
      import('datatables.net-responsive-dt'),
      import('jszip'),
    ]);

    if (report && !report.current()) return undefined;
    DataTable.Buttons.jszip(JSZip);
    if (DataTable.isDataTable(table)) {
      new DataTable.Api(table).destroy();
    }

    if (!table.tHead?.rows.length) {
      const firstRow = table.tBodies[0]?.rows[0];
      if (!firstRow || firstRow.cells.length === 0) {
        throw new Error('La tabla debe tener encabezados o al menos una fila con columnas.');
      }
      const heading = table.createTHead().insertRow();
      Array.from(firstRow.cells).forEach((_, index) => {
        const cell = document.createElement('th');
        cell.textContent = firstRow.cells.length === 2
          ? ['Problema', 'Detalles'][index]
          : `Columna ${index + 1}`;
        heading.appendChild(cell);
      });
    }

    return new DataTable(table, {
      lengthMenu: [10, 20, 30, { value: -1, label: 'Todos' }],
      responsive: !report,
      ...(report ? { layout: {
        topStart: report.success ? 'buttons' : null,
        ...(!report.success && { top2Start: 'buttons', bottom2End: { paging: { firstLast: false } } }),
        topEnd: 'search', bottomStart: 'info', bottomEnd: report.success ? 'paging' : null,
      } } : { dom: '<"resultado-carga__controles"Bf>rt<"resultado-carga__pie"ip>' }),
      buttons: [
        {
          extend: 'copy',
          text: '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M8 4h11v14H8zM5 7v13h11"/></svg> Copiar',
          className: 'btn-sm btn-outline-info',
          title: null,
          messageTop: null,
          exportOptions: { modifier: { page: 'all' }, ...(report && { escapeExcelFormula: true }) },
        },
        {
          extend: 'excel',
          text: '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M12 3v12m0 0 5-5m-5 5-5-5M5 20h14"/></svg> Exportar',
          className: 'btn-sm btn-outline-success',
          filename,
          title: null,
          messageTop: null,
          exportOptions: { modifier: { page: 'all' }, ...(report && { escapeExcelFormula: true }) },
        },
      ],
      language: {
        decimal: '',
        emptyTable: 'No hay información disponible',
        info: 'Mostrando de _START_ a _END_ de _TOTAL_ registros',
        infoEmpty: 'Mostrando 0 a 0 de 0 registros',
        infoFiltered: '(filtro de _MAX_ registros)',
        infoPostFix: '',
        thousands: ',',
        lengthMenu: 'Mostrar _MENU_ registros',
        loadingRecords: 'Cargando...',
        processing: 'Procesando...',
        search: 'Buscar',
        zeroRecords: 'No se encontraron coincidencias',
        paginate: {
          first: 'Primera',
          last: 'Última',
          next: 'Siguiente',
          previous: 'Anterior',
        },
        aria: {
          orderable: ': activar para ordenar',
          orderableReverse: ': activar para invertir el orden',
          orderableRemove: ': activar para quitar el orden',
        },
      },
    });
  }
}

import { NgModule, type Type } from '@angular/core';
import { type Data, RouterModule, Routes } from '@angular/router';
import { MainLayout } from './layout/main-layout';
import { Home } from './pages/home/home';
import { BonosTransporte } from './pages/bonos-transporte/bonos-transporte';
import { CierreVirtual } from './pages/cierre-virtual/cierre-virtual';
import { EmpleadosLideres } from './pages/empleados-lideres/empleados-lideres';
import { Enfoque } from './pages/enfoque/enfoque';
import { EnfoqueDocumentacion } from './pages/enfoque/EnfoqueDocumentacion';
import { ExceptionsUpload } from './pages/exceptions-upload/exceptions-upload';
import { MultiTiendaFijoEntrada } from './pages/multi-tienda-fijo-entrada/multi-tienda-fijo-entrada';
import { MultiTiendaFijoEntradaDocumentacion } from './pages/multi-tienda-fijo-entrada/MultiTiendaFijoEntradaDocumentacion';
import { PagosManualesCarga } from './pages/pagos-manuales-carga/pagos-manuales-carga';
import { TiendasUpload } from './pages/tiendas-upload/tiendas-upload';
import { TiendasGanadoras } from './pages/tiendas-ganadoras/tiendas-ganadoras';
import { MttvEntradaEnfoque } from './pages/mttv-entrada-enfoque/mttv-entrada-enfoque';
import { MttvEntradaVentas } from './pages/mttv-entrada-ventas/mttv-entrada-ventas';
import { MttvEntrada } from './pages/mttv-entrada/mttv-entrada';
import { EmpleadosActivos } from './pages/empleados-activos/empleados-activos';
import { MontoDistribuibleCategoria } from './pages/monto-distribuible-categoria/monto-distribuible-categoria';
import { VentaMonto } from './pages/venta-monto/venta-monto';
import { VentaUnidadesCategoria } from './pages/venta-unidades-categoria/venta-unidades-categoria';
import { PorcentajeVenta } from './pages/porcentaje-venta/porcentaje-venta';
import { ConfiguracionDistribuciones } from './pages/configuracion-distribuciones/configuracion-distribuciones';
import { ConfigSalesPercentageCarga } from './pages/config-sales-percentage-carga/config-sales-percentage-carga';
import { HistEmpleadosActivos } from './pages/hist-empleados-activos/hist-empleados-activos';
import { ImportMetas } from './pages/import-metas/import-metas';
import { ImportVentas } from './pages/import-ventas/import-ventas';

function paginaConDocumentacion(
  path: string, component: Type<unknown>, title: string, guia: Type<unknown>, data: Data = {},
): Routes {
  return [
    { path: `${path}/documentacion`, component: guia, title: `Documentación: ${title}`,
      data: { guia: path, documentacion: true } },
    { path, component, title, data: { ...data, guia: path } },
  ];
}

const pages: Routes = [
  {
    path: 'home',
    component: Home,
    title: 'Home',
  },
  {
    path: 'BonosTransporte',
    component: BonosTransporte,
    title: 'Bonos Transporte',
  },
  {
    path: 'CierreVirtual',
    component: CierreVirtual,
    title: 'Cierre Virtual',
  },
  {
    path: 'EmpleadosLideres',
    component: EmpleadosLideres,
    title: 'Empleados Lideres',
  },
  ...paginaConDocumentacion('Enfoque', Enfoque, 'Enfoque', EnfoqueDocumentacion),
  {
    path: 'ExceptionsUpload',
    component: ExceptionsUpload,
    title: 'Carga de excepciones',
  },
  ...paginaConDocumentacion('MultiTiendaFijoEntrada', MultiTiendaFijoEntrada,
    'Multi Tienda Fijo Entrada', MultiTiendaFijoEntradaDocumentacion),
  {
    path: 'PagosManualesCarga',
    component: PagosManualesCarga,
    title: 'Carga de pagos manuales',
  },
  {
    path: 'TiendasUpload',
    component: TiendasUpload,
    title: 'Carga de tiendas',
  },
  {
    path: 'TiendasGanadoras',
    component: TiendasGanadoras,
    title: 'Tiendas Ganadoras',
  },
  ...paginaConDocumentacion('MTTVEntradaEnfoque', MttvEntradaEnfoque, 'Entrada Enfoque',
    EnfoqueDocumentacion, { grupoMenu: 'MultiTienda Variable', etiquetaMenu: '1.1 Entrada Enfoque' }),
  {
    path: 'MTTVEntradaVentas',
    component: MttvEntradaVentas,
    title: 'MTTV Entrada Ventas',
    data: { grupoMenu: 'MultiTienda Variable', etiquetaMenu: '1.2 Entrada Ventas' },
  },
  {
    path: 'MTTVEntrada',
    component: MttvEntrada,
    title: 'MTTV Entrada',
    data: { grupoMenu: 'MultiTienda Variable', etiquetaMenu: '1.3 Entrada' },
  },
  {
    path: 'EmpleadosActivos',
    component: EmpleadosActivos,
    title: 'Empleados Activos',
    data: { grupoMenu: 'Categoría' },
  },
  {
    path: 'MontoDistribuibleCategoria',
    component: MontoDistribuibleCategoria,
    title: 'Monto Distribuible Categoria',
    data: { grupoMenu: 'Categoría', etiquetaMenu: 'Monto Distribuible' },
  },
  {
    path: 'VentaMonto',
    component: VentaMonto,
    title: 'Venta Monto',
    data: { grupoMenu: 'Categoría' },
  },
  {
    path: 'VentaUnidadesCategoria',
    component: VentaUnidadesCategoria,
    title: 'Venta Unidades Categoria',
    data: { grupoMenu: 'Categoría', etiquetaMenu: 'Venta Unidades' },
  },
  {
    path: 'PorcentajeVenta',
    component: PorcentajeVenta,
    title: 'Porcentaje Venta',
    data: { grupoMenu: 'Categoría' },
  },
  {
    path: 'ConfiguracionDistribuciones',
    component: ConfiguracionDistribuciones,
    title: 'Configuracion Distribuciones',
    data: {
      grupoMenu: 'Incentivo Cerveza',
      etiquetaMenu: 'Configuración de Distribuciones',
    },
  },
  {
    path: 'ConfigSalesPercentageCarga',
    component: ConfigSalesPercentageCarga,
    title: 'Carga de porcentaje de ventas',
    data: {
      grupoMenu: 'Incentivo Cerveza',
      etiquetaMenu: 'Configuración Porcentaje de Ventas',
    },
  },
  {
    path: 'HistEmpleadosActivos',
    component: HistEmpleadosActivos,
    title: 'Historico Empleados Activos',
    data: {
      grupoMenu: 'Incentivo Cerveza',
      etiquetaMenu: 'Histórico Empleados Activos',
    },
  },
  {
    path: 'ImportMetas',
    component: ImportMetas,
    title: 'Importar Metas',
    data: { grupoMenu: 'Venta Sugerida', etiquetaMenu: 'Metas' },
  },
  {
    path: 'ImportVentas',
    component: ImportVentas,
    title: 'Importar Ventas',
    data: { grupoMenu: 'Venta Sugerida', etiquetaMenu: 'Ventas' },
  },
  {
    path: '',
    pathMatch: 'full',
    redirectTo: 'home',
  },
  {
    path: '**',
    redirectTo: 'home',
  },
];

const routes: Routes = [
  {
    path: '',
    component: MainLayout,
    children: pages,
  },
];

@NgModule({
  imports: [RouterModule.forChild(routes)],
  exports: [RouterModule],
})
export class MainRoutingModule {}

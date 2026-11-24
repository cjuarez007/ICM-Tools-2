import { NgModule } from '@angular/core';
import { RouterModule, Routes } from '@angular/router';
import { Home } from './pages/home/home';
import { BonosTransporte } from './pages/bonos-transporte/bonos-transporte';
import { CierreVirtual } from './pages/cierre-virtual/cierre-virtual';
import { EmpleadosLideres } from './pages/empleados-lideres/empleados-lideres';
import { Enfoque } from './pages/enfoque/enfoque';
import { ExceptionsUpload } from './pages/exceptions-upload/exceptions-upload';
import { MultiTiendaFijoEntrada } from './pages/multi-tienda-fijo-entrada/multi-tienda-fijo-entrada';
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
import { MainLayout } from './layout/main-layout';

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
  {
    path: 'Enfoque',
    component: Enfoque,
    title: 'Enfoque',
  },
  {
    path: 'ExceptionsUpload',
    component: ExceptionsUpload,
    title: 'Carga de excepciones',
  },
  {
    path: 'MultiTiendaFijoEntrada',
    component: MultiTiendaFijoEntrada,
    title: 'Multi Tienda Fijo Entrada',
  },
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
  {
    path: 'MTTVEntradaEnfoque',
    component: MttvEntradaEnfoque,
    title: 'MTTV Entrada Enfoque',
    data: { grupoMenu: 'MultiTienda Variable', etiquetaMenu: '1.1 Entrada Enfoque' },
  },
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
    data: { grupoMenu: 'Categor\u00eda' },
  },
  {
    path: 'MontoDistribuibleCategoria',
    component: MontoDistribuibleCategoria,
    title: 'Monto Distribuible Categoria',
    data: { grupoMenu: 'Categor\u00eda', etiquetaMenu: 'Monto Distribuible' },
  },
  {
    path: 'VentaMonto',
    component: VentaMonto,
    title: 'Venta Monto',
    data: { grupoMenu: 'Categor\u00eda' },
  },
  {
    path: 'VentaUnidadesCategoria',
    component: VentaUnidadesCategoria,
    title: 'Venta Unidades Categoria',
    data: { grupoMenu: 'Categor\u00eda', etiquetaMenu: 'Venta Unidades' },
  },
  {
    path: 'PorcentajeVenta',
    component: PorcentajeVenta,
    title: 'Porcentaje Venta',
    data: { grupoMenu: 'Categor\u00eda' },
  },
  {
    path: 'ConfiguracionDistribuciones',
    component: ConfiguracionDistribuciones,
    title: 'Configuracion Distribuciones',
    data: {
      grupoMenu: 'Incentivo Cerveza',
      etiquetaMenu: 'Configuraci\u00f3n de Distribuciones',
    },
  },
  {
    path: 'ConfigSalesPercentageCarga',
    component: ConfigSalesPercentageCarga,
    title: 'Carga de porcentaje de ventas',
    data: {
      grupoMenu: 'Incentivo Cerveza',
      etiquetaMenu: 'Configuraci\u00f3n Porcentaje de Ventas',
    },
  },
  {
    path: 'HistEmpleadosActivos',
    component: HistEmpleadosActivos,
    title: 'Historico Empleados Activos',
    data: {
      grupoMenu: 'Incentivo Cerveza',
      etiquetaMenu: 'Hist\u00f3rico Empleados Activos',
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
  {
    path: 'Enfoque',
    component: Enfoque,
    title: 'Enfoque',
  },
  {
    path: 'ExceptionsUpload',
    component: ExceptionsUpload,
    title: 'Carga de excepciones',
  },
  {
    path: 'MultiTiendaFijoEntrada',
    component: MultiTiendaFijoEntrada,
    title: 'Multi Tienda Fijo Entrada',
  },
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
  {
    path: 'MTTVEntradaEnfoque',
    component: MttvEntradaEnfoque,
    title: 'MTTV Entrada Enfoque',
    data: { grupoMenu: 'MultiTienda Variable', etiquetaMenu: '1.1 Entrada Enfoque' },
  },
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

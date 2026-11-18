import { NgModule } from '@angular/core';
import { RouterModule, Routes } from '@angular/router';
import { MainLayout } from './layout/main-layout';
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

const routes: Routes = [
  {
    path: '',
    component: MainLayout,
    children: [
      {
        path: 'home',
        component: Home,
      },
      {
        path: 'BonosTransporte',
        component: BonosTransporte,
      },
      {
        path: 'CierreVirtual',
        component: CierreVirtual,
      },
      {
        path: 'EmpleadosLideres',
        component: EmpleadosLideres,
      },
      {
        path: 'Enfoque',
        component: Enfoque,
      },
      {
        path: 'ExceptionsUpload',
        component: ExceptionsUpload,
      },
      {
        path: 'MultiTiendaFijoEntrada',
        component: MultiTiendaFijoEntrada,
      },
      {
        path: 'PagosManualesCarga',
        component: PagosManualesCarga,
      },
      {
        path: 'TiendasUpload',
        component: TiendasUpload,
      },
      {
        path: 'TiendasGanadoras',
        component: TiendasGanadoras,
      },
      {
        path: 'MTTVEntradaEnfoque',
        component: MttvEntradaEnfoque,
      },
      {
        path: 'MTTVEntradaVentas',
        component: MttvEntradaVentas,
      },
      {
        path: 'MTTVEntrada',
        component: MttvEntrada,
      },
      {
        path: 'EmpleadosActivos',
        component: EmpleadosActivos,
      },
      {
        path: 'MontoDistribuibleCategoria',
        component: MontoDistribuibleCategoria,
      },
      {
        path: 'VentaMonto',
        component: VentaMonto,
      },
      {
        path: 'VentaUnidadesCategoria',
        component: VentaUnidadesCategoria,
      },
      {
        path: 'PorcentajeVenta',
        component: PorcentajeVenta,
      },
      {
        path: 'ConfiguracionDistribuciones',
        component: ConfiguracionDistribuciones,
      },
      {
        path: 'ConfigSalesPercentageCarga',
        component: ConfigSalesPercentageCarga,
      },
      {
        path: 'HistEmpleadosActivos',
        component: HistEmpleadosActivos,
      },
      {
        path: 'ImportMetas',
        component: ImportMetas,
      },
      {
        path: 'ImportVentas',
        component: ImportVentas,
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
    ],
  },
];

@NgModule({
  imports: [RouterModule.forChild(routes)],
  exports: [RouterModule],
})
export class MainRoutingModule {}

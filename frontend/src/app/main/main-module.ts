import { NgModule } from '@angular/core';
import { CommonModule } from '@angular/common';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { MatToolbarModule } from '@angular/material/toolbar';
import { MatSidenavModule } from '@angular/material/sidenav';
import { ReactiveFormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';
import { MainRoutingModule } from './main-routing-module';
import { MainLayout } from './layout/main-layout';
import { Home } from './pages/home/home';
import { AngularMaterialModule } from '../shared/angular-material/angular-material-module';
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
import { PanelCarga } from './components/panel-carga/panel-carga';
import { PanelCargaBonosTransporte } from './components/panel-carga-bonos-transporte/panel-carga-bonos-transporte';
import { PanelDobleCarga } from './components/panel-doble-carga/panel-doble-carga';
import { Encabezado } from './components/encabezado/encabezado';
import { Menu } from './components/menu/menu';
import { LoadingBar } from '../shared/loading-bar/loading-bar';
import { ImportStatus } from '../shared/components/import-status/import-status';
import { BonosTransporteAutorizacion } from './pages/bonos-transporte-autorizacion/bonos-transporte-autorizacion';

@NgModule({
  declarations: [
    MainLayout,
    Home,
    BonosTransporte,
    CierreVirtual,
    EmpleadosLideres,
    Enfoque,
    ExceptionsUpload,
    MultiTiendaFijoEntrada,
    PagosManualesCarga,
    TiendasUpload,
    TiendasGanadoras,
    MttvEntradaEnfoque,
    MttvEntradaVentas,
    MttvEntrada,
    EmpleadosActivos,
    MontoDistribuibleCategoria,
    VentaMonto,
    VentaUnidadesCategoria,
    PorcentajeVenta,
    ConfiguracionDistribuciones,
    ConfigSalesPercentageCarga,
    HistEmpleadosActivos,
    ImportMetas,
    ImportVentas,
    PanelCarga,
    PanelCargaBonosTransporte,
    PanelDobleCarga,
    Encabezado,
    Menu,
    ImportStatus,
    BonosTransporteAutorizacion,
  ],
  imports: [
    CommonModule,
    RouterModule,
    ReactiveFormsModule,
    MainRoutingModule,
    AngularMaterialModule,
    MatButtonModule,
    MatIconModule,
    MatMenuModule,
    MatToolbarModule,
    MatSidenavModule,
    LoadingBar,
  ],
})
export class MainModule {}

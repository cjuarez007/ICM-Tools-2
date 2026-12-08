import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ConfigService } from '../../../shared/config/config.service';
import { TiendasGanadorasService } from './tiendas-ganadoras.service';

describe('TiendasGanadorasService', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), TiendasGanadorasService],
    });
  });

  afterEach(() => TestBed.inject(HttpTestingController).verify());

  it('uses the current configured URL for every endpoint', async () => {
    const config = TestBed.inject(ConfigService);
    const service = TestBed.inject(TiendasGanadorasService);
    const http = TestBed.inject(HttpTestingController);

    let loading = config.load();
    http.expectOne('config/config.json').flush({ apiUrlDev: 'http://localhost:4200/' });
    await loading;

    service.checkAccess().subscribe();
    http.expectOne('http://localhost:4200/api/tiendasganadoras/access').flush({ loginPage: '/login' });
    service.uploadFile(new File(['test'], 'test.csv')).subscribe();
    http.expectOne('http://localhost:4200/api/tiendasganadoras/uploadfile').flush({ d: true, r: '' });
    service.insertData({ FileType: 'TiendasGanadoras', Extension: '.csv' }).subscribe();
    http.expectOne('http://localhost:4200/api/tiendasganadoras/insertdata').flush({ d: 1, r: '' });
    service.uploadData().subscribe();
    http.expectOne('http://localhost:4200/api/tiendasganadoras/uploaddata').flush({ d: 1, r: '' });

    loading = config.load();
    http.expectOne('config/config.json').flush({ apiUrlDev: 'http://localhost:8080' });
    await loading;
    service.checkAccess().subscribe();
    http.expectOne('http://localhost:8080/api/tiendasganadoras/access').flush({ loginPage: '/login' });
  });
});

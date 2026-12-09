import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ConfigService } from '../../../shared/config/config.service';
import { BonosTransporteService } from './bonos-transporte.service';

describe('BonosTransporteService', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), BonosTransporteService],
    });
  });

  afterEach(() => TestBed.inject(HttpTestingController).verify());

  it('uses the current configured URL for the endpoints', async () => {
    const config = TestBed.inject(ConfigService);
    const service = TestBed.inject(BonosTransporteService);
    const http = TestBed.inject(HttpTestingController);

    let loading = config.load();
    http.expectOne('config/config.json').flush({ apiUrlDev: 'http://localhost:4200/' });
    await loading;
    service.checkAccess().subscribe((access) => expect(access.model).toBe('DEBUG'));
    const access = http.expectOne('http://localhost:4200/api/bonostransporte/access');
    expect(access.request.method).toBe('GET');
    access.flush({ model: 'DEBUG' });
    service.getSocieties().subscribe((societies) => {
      expect(societies).toEqual([{ IDSociety: '10', Description: 'Sociedad' }]);
    });
    const societies = http.expectOne('http://localhost:4200/api/bonostransporte/societies');
    expect(societies.request.method).toBe('GET');
    societies.flush([{ IDSociety: '10', Description: 'Sociedad' }]);
    service.getPersonnelDivisions('A & B').subscribe((divisions) => {
      expect(divisions).toEqual([{ personalDivision: '01', description: 'División' }]);
    });
    const divisions = http.expectOne((request) =>
      request.url === 'http://localhost:4200/api/bonostransporte/personneldivisions'
      && request.params.get('Society') === 'A & B');
    expect(divisions.request.method).toBe('GET');
    divisions.flush([{ personalDivision: '01', description: 'División' }]);
    const file = new File(['data'], 'bonos.csv');
    service.uploadFile(file).subscribe();
    const upload = http.expectOne('http://localhost:4200/api/bonostransporte/uploadfile');
    expect(upload.request.method).toBe('POST');
    expect(upload.request.body instanceof FormData).toBe(true);
    expect(upload.request.body.get('file')).toBe(file);
    upload.flush({ d: true, r: 'OK' });
    service.insertData({
      FileType: 'BonosTransporte', Extension: '.xlsx',
      Period: '1', Society: '1', PersonnelDivision: '1',
    }).subscribe();
    http.expectOne('http://localhost:4200/api/bonostransporte/insertData').flush({ d: { Success: true } });
    service.validateInfo().subscribe();
    http.expectOne('http://localhost:4200/api/bonostransporte/ValidateInfo').flush({ d: { Success: true } });

    loading = config.load();
    http.expectOne('config/config.json').flush({ apiUrlDev: 'http://localhost:8080' });
    await loading;
    service.validateInfo().subscribe();
    http.expectOne('http://localhost:8080/api/bonostransporte/ValidateInfo').flush({ d: { Success: true } });
  });
});

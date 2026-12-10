import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

@Injectable({ providedIn: 'root' })
export class ConfigService {
  private readonly http = inject(HttpClient);
  private configuredApiUrl: string | undefined;

  get apiUrl(): string {
    if (this.configuredApiUrl === undefined) {
      throw new Error('La configuracion de la API todavia no se ha cargado.');
    }
    return this.configuredApiUrl;
  }

  async load(): Promise<void> {
    const config = await firstValueFrom(this.http.get<unknown>('config/config.json'));
    if (
      typeof config !== 'object' ||
      config === null ||
      !('apiUrlDev' in config) ||
      typeof config.apiUrlDev !== 'string' ||
      config.apiUrlDev.trim() === ''
    ) {
      throw new Error('La configuracion no contiene una apiUrlDev valida.');
    }
    this.configuredApiUrl = config.apiUrlDev;
  }
}

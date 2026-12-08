import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ConfigService } from '../../../shared/config/config.service';

@Injectable()
export class LoginService {
  private readonly http = inject(HttpClient);
  private readonly config = inject(ConfigService);
  private readonly pageUrl = '/api/login';

  private get baseUrl(): string {
    return `${this.config.apiUrl.replace(/\/+$/, '')}${this.pageUrl}`;
  }

  createSession(): Observable<void> {
    return this.http.post<void>(this.baseUrl, {});
  }
}

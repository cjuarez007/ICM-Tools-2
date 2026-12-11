import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { UploadResponse } from './upload-response';


@Injectable({
  providedIn: 'root'
})
export class FileUploadService {

  private readonly baseUrl = '/api/file';

  constructor(private http: HttpClient) {}

  uploadFile(screen: string, file: File): Observable<UploadResponse> {
    const body = new FormData();
    body.append('file', file);

    return this.http.post<UploadResponse>(
      `${this.baseUrl}/${screen}/uploadfile`,
      body
    );
  }
}
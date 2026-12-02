import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { firstValueFrom, Observable } from 'rxjs';
import { FileDeleteService } from '../file-delete/file-delete.service';

/**
 * Descarga un archivo de resultados y solicita su eliminación del servidor.
 * Debe proveerse junto a FileDeleteService y FormStatusService por pantalla.
 */
@Injectable()
export class FileDownloadService {
  constructor(
    private readonly http: HttpClient,
    private readonly fileDelete: FileDeleteService,
  ) {}

  async downloadAndDeleteFile(serverFilePath: string,
    deleteFile: (path: string) => Observable<void> = path => this.fileDelete.deleteFile(path)): Promise<void> {
    if (!serverFilePath || !serverFilePath.trim()) {
      throw new Error('Se requiere una ruta de archivo válida para descargar y eliminar');
    }

    const filename = serverFilePath.split('\\').pop()?.split('/').pop();
    if (!filename || !filename.trim()) {
      throw new Error('No se pudo determinar el nombre del archivo');
    }

    const blob = await firstValueFrom(
      this.http.get(`/api/files/download?filename=${encodeURIComponent(filename)}`, {
        responseType: 'blob',
      }),
    );

    const anchor = document.createElement('a');
    const url = URL.createObjectURL(blob);
    try {
      anchor.style.display = 'none';
      anchor.href = url;
      anchor.download = filename;
      document.body.appendChild(anchor);
      anchor.click();
    } finally {
      anchor.remove();
      URL.revokeObjectURL(url);
    }

    await firstValueFrom(deleteFile(serverFilePath));
  }
}

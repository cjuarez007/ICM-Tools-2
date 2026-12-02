import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { FileDeleteService } from '../file-delete/file-delete.service';
import { FileCheckRequest } from '../shared.models';

/**
 * Finaliza la importacion eliminando el archivo cargado por el usuario actual.
 */
@Injectable()
export class InsertDataCompletionService {
  constructor(private readonly fileDelete: FileDeleteService) {}

  insertDataOnComplete(requestData: FileCheckRequest): Observable<void> {
    return this.fileDelete.deleteUploadedFile({
      FileType: requestData.FileType,
      Extension: requestData.Extension,
    });
  }
}

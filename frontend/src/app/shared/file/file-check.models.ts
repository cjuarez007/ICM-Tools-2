export interface FileCheckRequest {
  FileType: string;
  Extension: string;
}

export interface FileCheckResponse {
  d: boolean | string;
  m?: string;
}
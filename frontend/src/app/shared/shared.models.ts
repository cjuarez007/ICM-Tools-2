export interface CatalogOption {
  value: string | number;
  text: string;
  label?: string;
}

export interface FileValidationResponse {
  d: boolean | string;
  m?: string;
}

export interface PersonnelDivisionOption {
  PersonnelDivisionValue: string | number;
  PersonnelDivisionName: string;
}

export interface PersonnelDivisionResponse {
  l: PersonnelDivisionOption[];
}

export interface PageConfig {
  Society: string;
  FileType: string;
  Extension: string;
  CargaPrevia?: 'xlsx' | 'csv' | 'txt' | 'start' | '';
  CargaPrevia1?: 'xlsx' | 'csv' | 'txt' | 'start' | '';
  maxFileSize: number;
  columns: string[];
  nulleable_columns: string[];
  types: string[];
  LogPage: string;
  LogType: string;
  LogBody: string;
  apiUploadData: string;
  fileUploadSelector: string;
}

export interface FileCheckRequest {
  FileType: string;
  Extension: string;
}

export interface ValidateExcelRequest {
  FileType: string;
  Extension: string;
  columns: string[];
  nulleable_columns: string[];
  types: string[];
  LogPage: string;
  LogType: string;
  LogBody: string;
}

export interface ImportResponse {
  d: number | boolean;
  r?: string;
  f?: string;
  m?: string;
}

export interface ExcepcionesImportRequest extends FileCheckRequest {
  Society: string;
  PersonnelDivision: string;
}

export type FormStatus = 'newfile' | 'processing' | 'error' | 'fail' | 'success' | 'partial';

export interface FileValidationResult {
  valid: boolean;
  extension: string;
  message?: string;
}

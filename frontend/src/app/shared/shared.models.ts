export interface CatalogOption {
  // Legacy shared.js response
  Value?: string | number;
  Text?: string;

  // Angular normalized response
  value: string | number;
  text: string;
  label?: string;
}

export interface SharedPersonnelDivision {
  personalDivision: string;
  description: string;
}

export interface PersonnelDivisionOption {
  PersonnelDivisionValue: string | number;
  PersonnelDivisionName: string;
}

export interface PersonnelDivisionResponse {
  l: PersonnelDivisionOption[];
}

export interface PeriodResponse {
  periodId: string;
  periodName: string;
}

export interface PageConfig {
  Society: string;
  FileType: string;
  Extension: string;
  SecondaryExtension?: string;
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
  nulleable_columns?: string[];
  types: string[];
  LogPage: string;
  LogType: string;
  LogBody: string;
}

export interface FileValidationResponse {
  d: boolean | string;
  m?: string;
}

export type FileCheckResponse = FileValidationResponse;
export type ValidateExcelResponse = FileValidationResponse;

export interface ImportResponse {
  registros?: { enviados: number; insertados: number; invalidos: number };
  d: number | boolean;
  r?: string;
  f?: string | null;
  m?: string;
}

export interface EnfoqueImportRequest extends FileCheckRequest {
  Society: string;
  PersonnelDivision: string;
}

export type FormStatus = 'newfile' | 'processing' | 'error' | 'fail' | 'success' | 'partial';

export interface FileValidationResult {
  valid: boolean;
  extension: string;
  message?: string;
}

export type ImportResultCode = 1 | 2 | 3 | 4 | 5 | 6;

export interface ImportResult {
  code: ImportResultCode;
  requiresDownload: boolean;
  isSuccess: boolean;
  isPartial: boolean;
  requiresReview: boolean;
  message?: string;
  file?: string;
}

export interface ImportFormState {
  status: FormStatus;
  progress: number;
  message?: string;
  downloadFile?: string;
  selectors?: number;
}

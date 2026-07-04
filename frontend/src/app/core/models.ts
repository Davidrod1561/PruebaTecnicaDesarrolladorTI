export type TipoPoliza = 'INDIVIDUAL' | 'COLECTIVA';
export type EstadoPoliza = 'ACTIVA' | 'RENOVADA' | 'CANCELADA';
export type EstadoRiesgo = 'ACTIVO' | 'CANCELADO';
export type Rol = 'ADMIN' | 'CONSULTA';

export interface Usuario {
  username: string;
  nombre: string;
  rol: Rol;
}

export interface LoginResponse {
  token: string;
  tipo: string;
  expiraEnSegundos: number;
  usuario: Usuario;
}

export interface Poliza {
  id: number;
  numeroPoliza: string;
  tipo: TipoPoliza;
  estado: EstadoPoliza;
  tomador: string;
  fechaInicio: string;
  fechaFin: string;
  vigenciaMeses: number;
  canonMensual: number;
  prima: number;
  cantidadRiesgos: number;
}

export interface Riesgo {
  id: number;
  polizaId: number;
  direccionInmueble: string;
  arrendatario: string;
  estado: EstadoRiesgo;
}

/** Formato de error que devuelve el backend (ErrorResponse). */
export interface ApiError {
  timestamp: string;
  status: number;
  error: string;
  message: string;
  path: string;
}

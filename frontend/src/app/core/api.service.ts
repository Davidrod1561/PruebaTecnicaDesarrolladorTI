import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Poliza, Riesgo, TipoPoliza } from './models';

@Injectable({ providedIn: 'root' })
export class ApiService {

  private http = inject(HttpClient);

  listarPolizas(tipo: string, estado: string): Observable<Poliza[]> {
    let params = new HttpParams();
    if (tipo) {
      params = params.set('tipo', tipo);
    }
    if (estado) {
      params = params.set('estado', estado);
    }
    return this.http.get<Poliza[]>('/polizas', { params });
  }

  listarRiesgos(polizaId: number): Observable<Riesgo[]> {
    return this.http.get<Riesgo[]>(`/polizas/${polizaId}/riesgos`);
  }

  crearPoliza(datos: {
    tipo: TipoPoliza;
    tomador: string;
    fechaInicio: string;
    vigenciaMeses: number;
    canonMensual: number;
    direccionInmueble?: string;
  }): Observable<Poliza> {
    return this.http.post<Poliza>('/polizas', datos);
  }

  renovarPoliza(polizaId: number, ipcPorcentaje?: number): Observable<Poliza> {
    const cuerpo = ipcPorcentaje != null ? { ipcPorcentaje } : {};
    return this.http.post<Poliza>(`/polizas/${polizaId}/renovar`, cuerpo);
  }

  cancelarPoliza(polizaId: number): Observable<Poliza> {
    return this.http.post<Poliza>(`/polizas/${polizaId}/cancelar`, {});
  }

  agregarRiesgo(polizaId: number, riesgo: { direccionInmueble: string; arrendatario: string }): Observable<Riesgo> {
    return this.http.post<Riesgo>(`/polizas/${polizaId}/riesgos`, riesgo);
  }

  cancelarRiesgo(riesgoId: number): Observable<Riesgo> {
    return this.http.post<Riesgo>(`/riesgos/${riesgoId}/cancelar`, {});
  }
}

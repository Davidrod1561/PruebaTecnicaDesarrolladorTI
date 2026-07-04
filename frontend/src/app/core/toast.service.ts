import { Injectable, signal } from '@angular/core';

export interface Toast {
  id: number;
  tipo: 'exito' | 'error';
  mensaje: string;
}

/** Notificaciones simples en pantalla, se autodescartan a los 4 segundos. */
@Injectable({ providedIn: 'root' })
export class ToastService {

  readonly toasts = signal<Toast[]>([]);
  private secuencia = 0;

  exito(mensaje: string): void {
    this.agregar('exito', mensaje);
  }

  error(mensaje: string): void {
    this.agregar('error', mensaje);
  }

  private agregar(tipo: Toast['tipo'], mensaje: string): void {
    const toast: Toast = { id: ++this.secuencia, tipo, mensaje };
    this.toasts.update(actuales => [...actuales, toast]);
    setTimeout(() => this.toasts.update(actuales => actuales.filter(t => t.id !== toast.id)), 4000);
  }
}

import { Injectable, computed, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, tap } from 'rxjs';
import { LoginResponse, Usuario } from './models';

const TOKEN_KEY = 'polizas.token';
const USUARIO_KEY = 'polizas.usuario';

/**
 * Maneja el login contra /auth/login y guarda el JWT y el usuario.
 * Nota: se usa localStorage por simplicidad de la prueba; en producción
 * evaluaría una cookie httpOnly para mitigar XSS.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {

  private http = inject(HttpClient);

  readonly usuario = signal<Usuario | null>(this.restaurarUsuario());
  readonly esAdmin = computed(() => this.usuario()?.rol === 'ADMIN');

  get token(): string | null {
    return localStorage.getItem(TOKEN_KEY);
  }

  login(credenciales: { username: string; password: string }): Observable<LoginResponse> {
    return this.http.post<LoginResponse>('/auth/login', credenciales).pipe(
      tap(respuesta => {
        localStorage.setItem(TOKEN_KEY, respuesta.token);
        localStorage.setItem(USUARIO_KEY, JSON.stringify(respuesta.usuario));
        this.usuario.set(respuesta.usuario);
      })
    );
  }

  logout(): void {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USUARIO_KEY);
    this.usuario.set(null);
  }

  estaAutenticado(): boolean {
    return this.token !== null && this.usuario() !== null;
  }

  private restaurarUsuario(): Usuario | null {
    const guardado = localStorage.getItem(USUARIO_KEY);
    if (!guardado || !localStorage.getItem(TOKEN_KEY)) {
      return null;
    }
    try {
      return JSON.parse(guardado) as Usuario;
    } catch {
      return null;
    }
  }
}

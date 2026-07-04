import { Component, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { AuthService } from '../core/auth.service';
import { ApiError } from '../core/models';

@Component({
  selector: 'app-login',
  imports: [ReactiveFormsModule],
  template: `
    <div class="login-fondo">
      <form class="tarjeta login-tarjeta" [formGroup]="form" (ngSubmit)="entrar()">
        <div class="login-logo">🛡️</div>
        <h1>Gestión de Pólizas</h1>
        <p class="subtitulo">Pólizas de arrendamiento individuales y colectivas</p>

        <label for="username">Usuario</label>
        <input id="username" type="text" formControlName="username" autocomplete="username" placeholder="admin">

        <label for="password">Contraseña</label>
        <input id="password" type="password" formControlName="password" autocomplete="current-password" placeholder="••••••••">

        @if (mensajeError(); as mensaje) {
          <div class="alerta">{{ mensaje }}</div>
        }

        <button class="btn btn-primario btn-bloque" type="submit" [disabled]="form.invalid || cargando()">
          {{ cargando() ? 'Ingresando…' : 'Ingresar' }}
        </button>

        <div class="ayuda">
          <strong>Usuarios demo:</strong>
          <span><code>admin / admin123</code> — gestión completa</span>
          <span><code>consulta / consulta123</code> — solo lectura</span>
        </div>
      </form>
    </div>
  `,
})
export class LoginComponent {

  private fb = inject(NonNullableFormBuilder);
  private auth = inject(AuthService);
  private router = inject(Router);

  readonly cargando = signal(false);
  readonly mensajeError = signal('');

  readonly form = this.fb.group({
    username: ['', Validators.required],
    password: ['', Validators.required],
  });

  constructor() {
    if (this.auth.estaAutenticado()) {
      this.router.navigate(['/panel']);
    }
  }

  entrar(): void {
    if (this.form.invalid) {
      return;
    }
    this.cargando.set(true);
    this.mensajeError.set('');

    this.auth.login(this.form.getRawValue()).subscribe({
      next: () => this.router.navigate(['/panel']),
      error: (error: HttpErrorResponse) => {
        const api = error.error as Partial<ApiError> | null;
        this.mensajeError.set(api?.message ?? 'No fue posible conectar con el servidor');
        this.cargando.set(false);
      },
    });
  }
}

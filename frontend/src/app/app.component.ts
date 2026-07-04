import { Component, inject } from '@angular/core';
import { Router, RouterOutlet } from '@angular/router';
import { AuthService } from './core/auth.service';
import { ToastService } from './core/toast.service';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet],
  template: `
    @if (auth.usuario(); as usuario) {
      <header class="encabezado">
        <div class="marca">🛡️ <strong>Gestión de Pólizas</strong></div>
        <div class="sesion">
          <span class="nombre-usuario">{{ usuario.nombre }}</span>
          <span class="chip" [class.chip-admin]="usuario.rol === 'ADMIN'">{{ usuario.rol }}</span>
          <button class="btn btn-fantasma" (click)="salir()">Cerrar sesión</button>
        </div>
      </header>
    }

    <router-outlet />

    <div class="toasts">
      @for (toast of toasts.toasts(); track toast.id) {
        <div class="toast" [class.toast-error]="toast.tipo === 'error'">{{ toast.mensaje }}</div>
      }
    </div>
  `,
})
export class AppComponent {

  readonly auth = inject(AuthService);
  readonly toasts = inject(ToastService);
  private router = inject(Router);

  salir(): void {
    this.auth.logout();
    this.router.navigate(['/login']);
  }
}

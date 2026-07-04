import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { AuthService } from './auth.service';

/**
 * Agrega a cada petición la API key que exige el backend (identifica a la
 * aplicación cliente) y el Bearer token del usuario. Si el backend responde
 * 401 (token vencido o inválido), cierra la sesión y regresa al login.
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  const router = inject(Router);

  let peticion = req.clone({ setHeaders: { 'x-api-key': '123456' } });

  const token = auth.token;
  if (token && !req.url.includes('/auth/login')) {
    peticion = peticion.clone({ setHeaders: { Authorization: `Bearer ${token}` } });
  }

  return next(peticion).pipe(
    catchError((error: HttpErrorResponse) => {
      if (error.status === 401 && !req.url.includes('/auth/login')) {
        auth.logout();
        router.navigate(['/login']);
      }
      return throwError(() => error);
    })
  );
};

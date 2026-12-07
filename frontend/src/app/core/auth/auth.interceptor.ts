import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, from, switchMap, throwError } from 'rxjs';
import { ErrorApi } from '../api/problema-api';
import { AuthStore } from './auth.store';

/**
 * Agrega `Authorization: Bearer <token>` a las llamadas a los servicios (/api/...), renovando el
 * token antes si está por vencer. A otras URL (Keycloak, archivos) no les pone nada.
 *
 * Un 401 con token recién renovado no se arregla volviendo a iniciar sesión (Keycloak devolvería
 * el mismo token y entraría en un ciclo): se marca la sesión como rechazada y la app lo avisa.
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  if (!req.url.startsWith('/api/')) {
    return next(req);
  }
  const auth = inject(AuthStore);
  return from(auth.token()).pipe(
    switchMap((token) => next(req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }))),
    catchError((error: unknown) => {
      if (estado(error) === 401) {
        auth.marcarSesionRechazada();
      }
      return throwError(() => error);
    }),
  );
};

function estado(error: unknown): number | null {
  if (error instanceof ErrorApi) return error.status;
  if (error instanceof HttpErrorResponse) return error.status;
  return null;
}

import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { catchError, throwError } from 'rxjs';
import { ErrorApi, ProblemDetail } from './problema-api';

/**
 * Convierte toda respuesta de error en un {@link ErrorApi} con el ProblemDetail del backend.
 *
 * Si el cuerpo no es un ProblemDetail (red caída, 502 del proxy, HTML de nginx...), arma uno
 * con el estado HTTP para que quien consume siempre reciba la misma forma.
 * No muestra mensajes ni redirige: eso lo decide cada pantalla.
 */
export const problemDetailInterceptor: HttpInterceptorFn = (req, next) =>
  next(req).pipe(
    catchError((error: unknown) => {
      if (!(error instanceof HttpErrorResponse)) {
        return throwError(() => error);
      }
      return throwError(() => new ErrorApi(leerProblema(error)));
    }),
  );

function leerProblema(error: HttpErrorResponse): ProblemDetail {
  const cuerpo: unknown = error.error;
  if (esProblemDetail(cuerpo)) {
    return { ...cuerpo, status: cuerpo.status ?? error.status };
  }
  if (error.status === 0) {
    return {
      title: 'Servicio no disponible',
      status: 0,
      detail: 'No fue posible comunicarse con el servidor.',
    };
  }
  return { title: error.statusText || 'Error del servidor', status: error.status };
}

function esProblemDetail(valor: unknown): valor is ProblemDetail {
  // Solo objetos JSON planos: un ProgressEvent de red caída también tiene `type`.
  if (
    typeof valor !== 'object' ||
    valor === null ||
    Object.getPrototypeOf(valor) !== Object.prototype
  ) {
    return false;
  }
  const candidato = valor as Record<string, unknown>;
  return typeof candidato['title'] === 'string' || typeof candidato['type'] === 'string';
}

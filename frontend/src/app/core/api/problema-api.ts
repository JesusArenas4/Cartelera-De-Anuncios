/**
 * Cuerpo de error estándar de los servicios (RFC 9457, application/problem+json).
 * Spring lo produce con ProblemDetail; los campos de extensión llegan como propiedades extra.
 */
export interface ProblemDetail {
  readonly type?: string;
  readonly title?: string;
  readonly status?: number;
  readonly detail?: string;
  readonly instance?: string;
  readonly [extension: string]: unknown;
}

/**
 * Error que reciben los componentes y el estado cuando una llamada HTTP falla.
 * Siempre trae un ProblemDetail, aunque el backend no haya enviado uno (red caída, proxy, etc.).
 */
export class ErrorApi extends Error {
  constructor(readonly problema: ProblemDetail) {
    super(problema.detail ?? problema.title ?? 'Error al llamar al servidor');
    this.name = 'ErrorApi';
  }

  get status(): number {
    return this.problema.status ?? 0;
  }
}

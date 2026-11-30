import { Injectable, computed, inject, signal } from '@angular/core';
import { ErrorApi, ProblemDetail } from '../api/problema-api';
import { PublicacionResumen, PublicacionesApi } from '../api/publicaciones.api';

/**
 * Estado de la cartelera compartido entre componentes, con señales (sin NgRx).
 *
 * Solo guarda lo que respondió el backend: qué se muestra y qué no lo decide
 * publicaciones-service, nunca la interfaz.
 */
@Injectable({ providedIn: 'root' })
export class CarteleraStore {
  private readonly api = inject(PublicacionesApi);

  private readonly _publicaciones = signal<readonly PublicacionResumen[]>([]);
  private readonly _cargando = signal(false);
  private readonly _error = signal<ProblemDetail | null>(null);

  readonly publicaciones = this._publicaciones.asReadonly();
  readonly cargando = this._cargando.asReadonly();
  readonly error = this._error.asReadonly();

  readonly total = computed(() => this._publicaciones().length);
  readonly vacia = computed(
    () => !this._cargando() && this._error() === null && this.total() === 0,
  );

  cargar(): void {
    this._cargando.set(true);
    this._error.set(null);
    this.api.listar().subscribe({
      next: (publicaciones) => {
        this._publicaciones.set(publicaciones);
        this._cargando.set(false);
      },
      error: (error: unknown) => {
        this._error.set(
          error instanceof ErrorApi ? error.problema : { title: 'Error inesperado', status: 0 },
        );
        this._cargando.set(false);
      },
    });
  }
}

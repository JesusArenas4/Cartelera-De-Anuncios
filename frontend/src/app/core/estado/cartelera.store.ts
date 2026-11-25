import { Injectable, computed, inject, signal } from '@angular/core';
import { Subscription } from 'rxjs';
import { ErrorApi, ProblemDetail } from '../api/problema-api';
import { FiltroCartelera, PublicacionResumen, PublicacionesApi } from '../api/publicaciones.api';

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
  private readonly _filtro = signal<FiltroCartelera>({});
  private readonly _cargando = signal(false);
  private readonly _error = signal<ProblemDetail | null>(null);

  readonly publicaciones = this._publicaciones.asReadonly();
  readonly filtro = this._filtro.asReadonly();
  readonly cargando = this._cargando.asReadonly();
  readonly error = this._error.asReadonly();

  private peticion?: Subscription;

  readonly total = computed(() => this._publicaciones().length);
  readonly vacia = computed(
    () => !this._cargando() && this._error() === null && this.total() === 0,
  );

  /** Reemplaza el filtro y vuelve a cargar desde el principio. */
  filtrar(filtro: FiltroCartelera): void {
    const categoria = filtro.categoria?.trim();
    const autorId = filtro.autorId?.trim();
    this._filtro.set({
      ...(categoria ? { categoria } : {}),
      ...(autorId ? { autorId } : {}),
    });
    this.cargar();
  }

  cargar(): void {
    // Una respuesta atrasada del filtro anterior no debe pisar la del nuevo.
    this.peticion?.unsubscribe();
    this._cargando.set(true);
    this._error.set(null);
    this.peticion = this.api.listar(this._filtro()).subscribe({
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

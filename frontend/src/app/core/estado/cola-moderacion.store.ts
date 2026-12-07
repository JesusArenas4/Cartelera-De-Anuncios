import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, Subscription, catchError, of, switchMap, tap, timer } from 'rxjs';
import { ColaCasos, CasoPendiente, ModeracionApi } from '../api/moderacion.api';
import { ErrorApi, ProblemDetail } from '../api/problema-api';

/** Cada cuánto se vuelve a pedir la cola para que un caso nuevo aparezca sin recargar (HU-15). */
export const INTERVALO_SONDEO_MS = 5000;

/**
 * Estado de la cola de moderación, con señales.
 *
 * El orden (del más antiguo al más reciente) y qué cuenta como pendiente lo decide
 * moderacion-service; aquí solo se guarda la última respuesta. Mientras la página está abierta se
 * consulta de nuevo cada {@link INTERVALO_SONDEO_MS} ms, así el contador refleja un caso nuevo
 * poco después de que el evento llega a moderación.
 */
@Injectable({ providedIn: 'root' })
export class ColaModeracionStore {
  private readonly api = inject(ModeracionApi);

  private readonly _casos = signal<readonly CasoPendiente[]>([]);
  private readonly _pagina = signal(0);
  private readonly _totalPendientes = signal(0);
  private readonly _hayMas = signal(false);
  private readonly _cargando = signal(false);
  private readonly _error = signal<ProblemDetail | null>(null);

  readonly casos = this._casos.asReadonly();
  readonly pagina = this._pagina.asReadonly();
  readonly totalPendientes = this._totalPendientes.asReadonly();
  readonly hayMas = this._hayMas.asReadonly();
  readonly cargando = this._cargando.asReadonly();
  readonly error = this._error.asReadonly();

  readonly hayAnterior = computed(() => this._pagina() > 0);
  readonly vacia = computed(
    () => !this._cargando() && this._error() === null && this._casos().length === 0,
  );

  private sondeo?: Subscription;

  /** Carga la página actual ya y la vuelve a pedir cada {@link INTERVALO_SONDEO_MS} ms. */
  iniciarSondeo(): void {
    this.detenerSondeo();
    this._cargando.set(this._casos().length === 0);
    // switchMap: si una respuesta tarda más que el intervalo, la vieja se descarta.
    this.sondeo = timer(0, INTERVALO_SONDEO_MS)
      .pipe(switchMap(() => this.pedir(this._pagina())))
      .subscribe();
  }

  detenerSondeo(): void {
    this.sondeo?.unsubscribe();
    this.sondeo = undefined;
  }

  siguiente(): void {
    if (this._hayMas()) this.irA(this._pagina() + 1);
  }

  anterior(): void {
    if (this.hayAnterior()) this.irA(this._pagina() - 1);
  }

  private irA(pagina: number): void {
    this._pagina.set(pagina);
    if (this.sondeo) {
      this.iniciarSondeo();
    } else {
      this.pedir(pagina).subscribe();
    }
  }

  private pedir(pagina: number): Observable<ColaCasos | null> {
    return this.api.colaPendientes(pagina).pipe(
      tap((cola) => {
        this._casos.set(cola.elementos);
        this._totalPendientes.set(cola.totalPendientes);
        this._hayMas.set(cola.hayMas);
        this._error.set(null);
        this._cargando.set(false);
      }),
      // Un error no corta el sondeo: se muestra y se reintenta en la siguiente vuelta.
      catchError((error: unknown) => {
        this._error.set(
          error instanceof ErrorApi ? error.problema : { title: 'Error inesperado', status: 0 },
        );
        this._cargando.set(false);
        return of(null);
      }),
    );
  }
}

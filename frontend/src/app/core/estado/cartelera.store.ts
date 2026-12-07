import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, Subscription } from 'rxjs';
import { ErrorApi, ProblemDetail } from '../api/problema-api';
import {
  FiltroCartelera,
  Pagina,
  PublicacionCreada,
  PublicacionResumen,
  PublicacionesApi,
} from '../api/publicaciones.api';

/**
 * Estado de la cartelera compartido entre componentes, con señales (sin NgRx).
 *
 * Solo guarda lo que respondió el backend: qué se muestra y en qué orden lo decide
 * publicaciones-service, nunca la interfaz. Las páginas se acumulan con "cargar más"
 * siguiendo el cursor que entrega el servicio (HU-04).
 */
@Injectable({ providedIn: 'root' })
export class CarteleraStore {
  private readonly api = inject(PublicacionesApi);

  private readonly _publicaciones = signal<readonly PublicacionResumen[]>([]);
  private readonly _filtro = signal<FiltroCartelera>({});
  private readonly _siguienteCursor = signal<string | null>(null);
  private readonly _cargando = signal(false);
  private readonly _cargandoMas = signal(false);
  private readonly _error = signal<ProblemDetail | null>(null);

  readonly publicaciones = this._publicaciones.asReadonly();
  readonly filtro = this._filtro.asReadonly();
  readonly cargando = this._cargando.asReadonly();
  readonly cargandoMas = this._cargandoMas.asReadonly();
  readonly error = this._error.asReadonly();

  private peticion?: Subscription;

  readonly total = computed(() => this._publicaciones().length);
  readonly hayMas = computed(() => this._siguienteCursor() !== null);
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

  /** Carga la primera página y descarta lo acumulado. */
  cargar(): void {
    this._cargando.set(true);
    this._cargandoMas.set(false);
    this.pedir(this.api.listar(this._filtro()), (pagina) => {
      this._publicaciones.set(pagina.elementos);
      this._siguienteCursor.set(pagina.siguienteCursor);
    });
  }

  /** Agrega la página siguiente al final. No hace nada si no hay más o ya se está cargando. */
  cargarMas(): void {
    const cursor = this._siguienteCursor();
    if (cursor === null || this._cargando() || this._cargandoMas()) return;
    this._cargandoMas.set(true);
    this.pedir(this.api.listar(this._filtro(), cursor), (pagina) => {
      this._publicaciones.update((actuales) => [...actuales, ...pagina.elementos]);
      this._siguienteCursor.set(pagina.siguienteCursor);
    });
  }

  /** La publicación recién creada va primero: es la más nueva de la cartelera. */
  agregar(creada: PublicacionCreada): void {
    const resumen: PublicacionResumen = {
      id: Number(creada.id),
      titulo: creada.titulo,
      cuerpo: creada.cuerpo,
      categoria: creada.categoria,
      autorId: creada.autorId,
      fechaCreacion: creada.fechaCreacion,
    };
    this._publicaciones.update((actuales) => [resumen, ...actuales]);
    this._error.set(null);
  }

  actualizar(actualizada: PublicacionCreada): void {
    const idObjetivo = Number(actualizada.id);
    this._publicaciones.update((actuales) =>
      actuales.map((pub) =>
        pub.id === idObjetivo
          ? {
              ...pub,
              titulo: actualizada.titulo,
              cuerpo: actualizada.cuerpo,
              categoria: actualizada.categoria,
            }
          : pub,
      ),
    );
    this._error.set(null);
  }

  /** Saca de la lista una publicación que el servicio ya confirmó como borrada (HU-03). */
  quitar(id: number): void {
    this._publicaciones.update((actuales) => actuales.filter((pub) => pub.id !== id));
  }

  private pedir(
    peticion: Observable<Pagina<PublicacionResumen>>,
    alLlegar: (pagina: Pagina<PublicacionResumen>) => void,
  ): void {
    // Una respuesta atrasada (de otro filtro o de otra página) no debe pisar la nueva.
    this.peticion?.unsubscribe();
    this._error.set(null);
    this.peticion = peticion.subscribe({
      next: (pagina) => {
        alLlegar(pagina);
        this.terminar();
      },
      error: (error: unknown) => {
        this._error.set(
          error instanceof ErrorApi ? error.problema : { title: 'Error inesperado', status: 0 },
        );
        this.terminar();
      },
    });
  }

  private terminar(): void {
    this._cargando.set(false);
    this._cargandoMas.set(false);
  }
}

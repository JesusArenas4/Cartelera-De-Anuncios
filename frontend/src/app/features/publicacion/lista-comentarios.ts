import { DatePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  effect,
  inject,
  input,
  signal,
} from '@angular/core';
import { Subscription } from 'rxjs';
import { ErrorApi, ProblemDetail } from '../../core/api/problema-api';
import { Comentario, PublicacionesApi } from '../../core/api/publicaciones.api';

/**
 * Comentarios de una publicación, del más viejo al más nuevo, con "Ver más" (HU-13).
 * El orden y las páginas los decide el servicio; aquí solo se acumulan.
 */
@Component({
  selector: 'app-lista-comentarios',
  imports: [DatePipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (cargando()) {
      <p>Cargando comentarios…</p>
    } @else if (comentarios().length === 0 && !error()) {
      <p>Todavía no hay comentarios.</p>
    } @else {
      <ul aria-label="Comentarios">
        @for (c of comentarios(); track c.id) {
          <li>
            <p class="texto">{{ c.texto }}</p>
            <small>{{ c.fechaCreacion | date: 'short' }}</small>
          </li>
        }
      </ul>
    }
    @if (error(); as error) {
      <p role="alert">{{ error.detail ?? error.title }}</p>
    }
    @if (siguienteCursor() !== null && !cargando()) {
      <button type="button" (click)="verMas()" [disabled]="cargandoMas()">
        {{ cargandoMas() ? 'Cargando…' : 'Ver más comentarios' }}
      </button>
    }
  `,
  styles: `
    .texto {
      white-space: pre-line;
    }
  `,
})
export class ListaComentarios {
  private readonly api = inject(PublicacionesApi);

  readonly publicacionId = input.required<number>();

  protected readonly comentarios = signal<readonly Comentario[]>([]);
  protected readonly siguienteCursor = signal<string | null>(null);
  protected readonly cargando = signal(true);
  protected readonly cargandoMas = signal(false);
  protected readonly error = signal<ProblemDetail | null>(null);

  private peticion?: Subscription;

  constructor() {
    effect((alLimpiar) => {
      const id = this.publicacionId();
      this.comentarios.set([]);
      this.siguienteCursor.set(null);
      this.cargando.set(true);
      this.pedir(id, null);
      alLimpiar(() => this.peticion?.unsubscribe());
    });
  }

  protected verMas(): void {
    const cursor = this.siguienteCursor();
    if (cursor === null || this.cargandoMas()) return;
    this.cargandoMas.set(true);
    this.pedir(this.publicacionId(), cursor);
  }

  /**
   * Muestra al final un comentario recién creado (es el más nuevo). Si después llega en una
   * página siguiente no se repite.
   */
  agregar(comentario: Comentario): void {
    this.comentarios.update((actuales) => unir(actuales, [comentario]));
  }

  private pedir(publicacionId: number, cursor: string | null): void {
    this.peticion?.unsubscribe();
    this.error.set(null);
    this.peticion = this.api.comentarios(publicacionId, cursor).subscribe({
      next: (pagina) => {
        this.comentarios.update((actuales) =>
          // Un comentario agregado a mano antes de llegar a la última página llegaría de nuevo.
          cursor === null ? unir(pagina.elementos, actuales) : unir(actuales, pagina.elementos),
        );
        this.siguienteCursor.set(pagina.siguienteCursor);
        this.terminar();
      },
      error: (error: unknown) => {
        this.error.set(
          error instanceof ErrorApi ? error.problema : { title: 'Error inesperado', status: 0 },
        );
        this.terminar();
      },
    });
  }

  private terminar(): void {
    this.cargando.set(false);
    this.cargandoMas.set(false);
  }
}

/** Concatena sin repetir ids, conservando el primero que aparece. */
function unir(primeros: readonly Comentario[], despues: readonly Comentario[]): Comentario[] {
  const vistos = new Set(primeros.map((c) => c.id));
  return [...primeros, ...despues.filter((c) => !vistos.has(c.id))];
}

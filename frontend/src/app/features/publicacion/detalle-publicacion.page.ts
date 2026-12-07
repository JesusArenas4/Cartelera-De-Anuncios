import { DatePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  effect,
  inject,
  input,
  signal,
} from '@angular/core';
import { RouterLink } from '@angular/router';
import { ErrorApi, ProblemDetail } from '../../core/api/problema-api';
import { AuthStore } from '../../core/auth/auth.store';
import { Publicacion, PublicacionesApi } from '../../core/api/publicaciones.api';
import { FormularioComentario } from './formulario-comentario';
import { ListaComentarios } from './lista-comentarios';

/**
 * Detalle de una publicación (HU-11). El id llega de la ruta /publicaciones/:id.
 *
 * Un 404 se muestra como "no disponible" sin distinguir si no existe o fue ocultada: el
 * servicio tampoco lo distingue (RQ-01).
 */
@Component({
  selector: 'app-detalle-publicacion-page',
  imports: [DatePipe, RouterLink, FormularioComentario, ListaComentarios],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <p><a routerLink="/cartelera">← Volver a la cartelera</a></p>
    @if (cargando()) {
      <p>Cargando…</p>
    } @else if (noDisponible()) {
      <p>Esta publicación no existe o ya no está disponible.</p>
    } @else if (error(); as error) {
      <p role="alert">{{ error.detail ?? error.title }}</p>
    } @else if (publicacion(); as pub) {
      <article>
        <h1>{{ pub.titulo }}</h1>
        <p>
          <small>{{ pub.categoria }} · {{ pub.fechaCreacion | date: 'medium' }}</small>
        </p>
        <p class="cuerpo">{{ pub.cuerpo }}</p>
      </article>
      <section aria-labelledby="titulo-comentarios">
        <h2 id="titulo-comentarios">Comentarios</h2>
        <app-lista-comentarios #lista [publicacionId]="pub.id" />
        @if (auth.esAutor()) {
          <app-formulario-comentario [publicacionId]="pub.id" (comentado)="lista.agregar($event)" />
        }
      </section>
    }
  `,
  styles: `
    .cuerpo {
      white-space: pre-line;
    }
  `,
})
export class DetallePublicacionPage {
  private readonly api = inject(PublicacionesApi);
  /** Comentar es solo del autor (HU-12); el moderador lee sin el formulario. */
  protected readonly auth = inject(AuthStore);

  /** Parámetro :id de la ruta (withComponentInputBinding). */
  readonly id = input.required<string>();

  protected readonly publicacion = signal<Publicacion | null>(null);
  protected readonly cargando = signal(true);
  protected readonly noDisponible = signal(false);
  protected readonly error = signal<ProblemDetail | null>(null);

  constructor() {
    // Si la ruta cambia de id sin destruir el componente, se vuelve a cargar y se cancela la anterior.
    effect((alLimpiar) => {
      const id = this.id();
      this.cargando.set(true);
      this.noDisponible.set(false);
      this.error.set(null);
      this.publicacion.set(null);
      const peticion = this.api.detalle(id).subscribe({
        next: (pub) => {
          this.publicacion.set(pub);
          this.cargando.set(false);
        },
        error: (error: unknown) => {
          const problema =
            error instanceof ErrorApi ? error.problema : { title: 'Error inesperado', status: 0 };
          if (problema.status === 404) {
            this.noDisponible.set(true);
          } else {
            this.error.set(problema);
          }
          this.cargando.set(false);
        },
      });
      alLimpiar(() => peticion.unsubscribe());
    });
  }
}

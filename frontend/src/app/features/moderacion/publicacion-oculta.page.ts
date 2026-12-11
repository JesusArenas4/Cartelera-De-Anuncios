import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, effect, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ErrorApi, ProblemDetail } from '../../core/api/problema-api';
import { Publicacion, PublicacionesApi } from '../../core/api/publicaciones.api';

/**
 * El moderador revisa una publicación que se ocultó (HU-21), con el texto tal como quedó al
 * retirarla. Se llega desde el registro de decisiones; el id viene de /moderacion/ocultas/:id.
 *
 * Un 404 dice que no está oculta (o no existe), sin más detalle; un 403 lo decide el servicio y se
 * muestra su ProblemDetail.
 */
@Component({
  selector: 'app-publicacion-oculta-page',
  imports: [DatePipe, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <p><a routerLink="/moderacion">← Volver a moderación</a></p>
    @if (cargando()) {
      <p>Cargando…</p>
    } @else if (noOculta()) {
      <p>Esta publicación no existe o ya no está oculta.</p>
    } @else if (error(); as problema) {
      <p role="alert">{{ problema.detail ?? problema.title }}</p>
    } @else if (publicacion(); as pub) {
      <article>
        <p class="aviso" role="note">Oculta por moderación: los autores no la ven.</p>
        <h1>{{ pub.titulo }}</h1>
        <p>
          <small
            >{{ pub.categoria }} · {{ pub.fechaCreacion | date: 'medium' }} · autor
            {{ pub.autorId }}</small
          >
        </p>
        <p class="cuerpo">{{ pub.cuerpo }}</p>
      </article>
    }
  `,
  styles: `
    .cuerpo {
      white-space: pre-line;
    }
    .aviso {
      font-weight: 600;
    }
  `,
})
export class PublicacionOcultaPage {
  private readonly api = inject(PublicacionesApi);

  /** Parámetro :id de la ruta (withComponentInputBinding). */
  readonly id = input.required<string>();

  protected readonly publicacion = signal<Publicacion | null>(null);
  protected readonly cargando = signal(true);
  protected readonly noOculta = signal(false);
  protected readonly error = signal<ProblemDetail | null>(null);

  constructor() {
    effect((alLimpiar) => {
      const id = this.id();
      this.cargando.set(true);
      this.noOculta.set(false);
      this.error.set(null);
      this.publicacion.set(null);
      const peticion = this.api.oculta(id).subscribe({
        next: (pub) => {
          this.publicacion.set(pub);
          this.cargando.set(false);
        },
        error: (error: unknown) => {
          const problema =
            error instanceof ErrorApi ? error.problema : { title: 'Error inesperado', status: 0 };
          if (problema.status === 404) {
            this.noOculta.set(true);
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

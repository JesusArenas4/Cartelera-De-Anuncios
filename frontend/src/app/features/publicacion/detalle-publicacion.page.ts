import { DatePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  input,
  signal,
} from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { ErrorApi, ProblemDetail } from '../../core/api/problema-api';
import { AuthStore } from '../../core/auth/auth.store';
import { Publicacion, PublicacionesApi } from '../../core/api/publicaciones.api';
import { CarteleraStore } from '../../core/estado/cartelera.store';
import { DialogoJustificacion } from '../../shared/dialogo-justificacion';
import { FormularioComentario } from './formulario-comentario';
import { GaleriaImagenes } from './galeria-imagenes';
import { ListaComentarios } from './lista-comentarios';

/**
 * Detalle de una publicación (HU-11), con la galería de sus imágenes si tiene (HU-10). El id
 * llega de la ruta /publicaciones/:id.
 *
 * Un 404 se muestra como "no disponible" sin distinguir si no existe o fue ocultada: el
 * servicio tampoco lo distingue (RQ-01).
 *
 * El autor de la publicación ve además el botón para eliminarla, con confirmación (HU-03). El
 * moderador lo ve en las ajenas, pero antes tiene que escribir una justificación (HU-22). Quién
 * puede borrar lo decide el servicio con el token; aquí solo se esconde el botón a los demás.
 */
@Component({
  selector: 'app-detalle-publicacion-page',
  imports: [
    DatePipe,
    RouterLink,
    DialogoJustificacion,
    FormularioComentario,
    GaleriaImagenes,
    ListaComentarios,
  ],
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
        @if (pub.imagenes?.length) {
          <app-galeria-imagenes [publicacionId]="pub.id" [cantidad]="pub.imagenes?.length ?? 0" />
        }
        @if (esPropia()) {
          <div class="acciones">
            @if (confirmando()) {
              <p>¿Eliminar esta publicación? También se borrarán sus comentarios.</p>
              <button type="button" (click)="eliminar(pub.id)" [disabled]="eliminando()">
                {{ eliminando() ? 'Eliminando…' : 'Sí, eliminar' }}
              </button>
              <button type="button" (click)="confirmando.set(false)" [disabled]="eliminando()">
                Cancelar
              </button>
            } @else {
              <button type="button" (click)="confirmando.set(true)">Eliminar publicación</button>
            }
            @if (errorAlEliminar(); as mensaje) {
              <p role="alert">{{ mensaje }}</p>
            }
          </div>
        } @else if (auth.esModerador()) {
          <div class="acciones">
            @if (confirmando()) {
              <app-dialogo-justificacion
                accion="eliminar"
                [enviando]="eliminando()"
                (confirmado)="eliminar(pub.id, $event)"
                (cancelado)="confirmando.set(false)"
              />
            } @else {
              <button type="button" (click)="confirmando.set(true)">Eliminar como moderador</button>
            }
            @if (errorAlEliminar(); as mensaje) {
              <p role="alert">{{ mensaje }}</p>
            }
          </div>
        }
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
    .acciones {
      display: flex;
      flex-wrap: wrap;
      gap: 0.5rem;
      align-items: center;
    }
  `,
})
export class DetallePublicacionPage {
  private readonly api = inject(PublicacionesApi);
  private readonly cartelera = inject(CarteleraStore);
  private readonly router = inject(Router);
  /** Comentar es solo del autor (HU-12); el moderador lee sin el formulario. */
  protected readonly auth = inject(AuthStore);

  /** Parámetro :id de la ruta (withComponentInputBinding). */
  readonly id = input.required<string>();

  protected readonly publicacion = signal<Publicacion | null>(null);
  protected readonly cargando = signal(true);
  protected readonly noDisponible = signal(false);
  protected readonly error = signal<ProblemDetail | null>(null);

  protected readonly confirmando = signal(false);
  protected readonly eliminando = signal(false);
  protected readonly errorAlEliminar = signal<string | null>(null);

  /** Solo el autor que la escribió ve el botón de eliminar (el `sub` del token = `autorId`). */
  protected readonly esPropia = computed(() => {
    const publicacion = this.publicacion();
    const usuario = this.auth.usuario();
    return (
      publicacion !== null &&
      usuario !== null &&
      this.auth.esAutor() &&
      publicacion.autorId.toLowerCase() === usuario.id.toLowerCase()
    );
  });

  constructor() {
    // Si la ruta cambia de id sin destruir el componente, se vuelve a cargar y se cancela la anterior.
    effect((alLimpiar) => {
      const id = this.id();
      this.cargando.set(true);
      this.noDisponible.set(false);
      this.error.set(null);
      this.publicacion.set(null);
      this.confirmando.set(false);
      this.errorAlEliminar.set(null);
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

  protected eliminar(id: number, justificacion?: string): void {
    this.eliminando.set(true);
    this.errorAlEliminar.set(null);
    this.api.eliminar(id, justificacion).subscribe({
      next: () => {
        this.cartelera.quitar(id);
        this.eliminando.set(false);
        void this.router.navigateByUrl('/cartelera');
      },
      error: (error: unknown) => {
        const estado = error instanceof ErrorApi ? error.status : 0;
        this.errorAlEliminar.set(
          estado === 404
            ? 'Esta publicación ya no existe.'
            : estado === 403
              ? 'No puedes eliminar esta publicación.'
              : estado === 400 && error instanceof ErrorApi && error.problema.detail
                ? error.problema.detail
                : 'No se pudo eliminar la publicación. Intenta de nuevo.',
        );
        this.eliminando.set(false);
        this.confirmando.set(false);
      },
    });
  }
}

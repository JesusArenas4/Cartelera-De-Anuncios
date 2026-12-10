import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { PublicacionResumen } from '../../core/api/publicaciones.api';
import { AuthStore } from '../../core/auth/auth.store';
import { CarteleraStore } from '../../core/estado/cartelera.store';
import { BotonReportar } from './boton-reportar';
import { FiltrosCartelera } from './filtros-cartelera';
import { FormularioEdicionPublicacion } from './formulario-edicion-publicacion';
import { FormularioPublicacion } from './formulario-publicacion';

/** Página de la cartelera: la lista por páginas, con "cargar más" (HU-04). Solo refleja el estado. */
@Component({
  selector: 'app-cartelera-page',
  imports: [
    BotonReportar,
    DatePipe,
    RouterLink,
    FiltrosCartelera,
    FormularioPublicacion,
    FormularioEdicionPublicacion,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <h1>Cartelera</h1>
    @if (auth.esAutor()) {
      <app-formulario-publicacion />
    }
    <app-filtros-cartelera />
    @if (store.cargando()) {
      <p>Cargando…</p>
    } @else if (store.total() === 0 && store.error(); as error) {
      <p role="alert">{{ error.detail ?? error.title }}</p>
    } @else if (store.vacia()) {
      <p>No hay publicaciones.</p>
    } @else {
      <ul aria-label="Publicaciones">
        @for (pub of store.publicaciones(); track pub.id) {
          <li>
            <a [routerLink]="['/publicaciones', pub.id]"
              ><strong>{{ pub.titulo }}</strong></a
            >
            @if (esPropia(pub)) {
              <button type="button" (click)="iniciarEdicion(pub)">Editar</button>
            } @else if (auth.esModerador()) {
              <button type="button" (click)="iniciarEdicion(pub)">Editar como moderador</button>
            }
            <app-boton-reportar [publicacionId]="pub.id" />
            @if (enEdicionId() === pub.id) {
              <app-formulario-edicion-publicacion
                [publicacion]="pub"
                [requiereJustificacion]="!esPropia(pub)"
                (guardado)="cerrarEdicion()"
                (cancelar)="cerrarEdicion()"
              />
            }
            <small> · {{ pub.categoria }} · {{ pub.fechaCreacion | date: 'short' }}</small>
          </li>
        }
      </ul>
      @if (store.error(); as error) {
        <p role="alert">{{ error.detail ?? error.title }}</p>
      }
      @if (store.hayMas()) {
        <button type="button" (click)="store.cargarMas()" [disabled]="store.cargandoMas()">
          {{ store.cargandoMas() ? 'Cargando…' : 'Cargar más' }}
        </button>
      }
    }
  `,
})
export class CarteleraPage implements OnInit {
  protected readonly store = inject(CarteleraStore);
  protected readonly enEdicionId = signal<number | null>(null);
  /** Publicar es solo del autor (HU-01); el moderador ve la cartelera sin el formulario. */
  protected readonly auth = inject(AuthStore);

  ngOnInit(): void {
    this.store.cargar();
  }

  /** Editar sin justificación es solo del autor que la escribió (el `sub` del token = `autorId`). */
  protected esPropia(pub: PublicacionResumen): boolean {
    const usuario = this.auth.usuario();
    return (
      usuario !== null &&
      this.auth.esAutor() &&
      pub.autorId.toLowerCase() === usuario.id.toLowerCase()
    );
  }

  protected iniciarEdicion(pub: PublicacionResumen): void {
    this.enEdicionId.set(pub.id);
  }

  protected cerrarEdicion(): void {
    this.enEdicionId.set(null);
  }
}

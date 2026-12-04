import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, OnInit, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthStore } from '../../core/auth/auth.store';
import { CarteleraStore } from '../../core/estado/cartelera.store';
import { FiltrosCartelera } from './filtros-cartelera';
import { FormularioPublicacion } from './formulario-publicacion';

/** Página de la cartelera: la lista por páginas, con "cargar más" (HU-04). Solo refleja el estado. */
@Component({
  selector: 'app-cartelera-page',
  imports: [DatePipe, RouterLink, FiltrosCartelera, FormularioPublicacion],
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
  /** Publicar es solo del autor (HU-01); el moderador ve la cartelera sin el formulario. */
  protected readonly auth = inject(AuthStore);

  ngOnInit(): void {
    this.store.cargar();
  }
}
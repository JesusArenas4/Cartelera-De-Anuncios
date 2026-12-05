import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { PublicacionResumen } from '../../core/api/publicaciones.api';
import { CarteleraStore } from '../../core/estado/cartelera.store';
import { FiltrosCartelera } from './filtros-cartelera';
import { FormularioEdicionPublicacion } from './formulario-edicion-publicacion';
import { FormularioPublicacion } from './formulario-publicacion';

/** Página de la cartelera. Solo refleja el estado; el listado completo llega con su historia. */
@Component({
  selector: 'app-cartelera-page',
  imports: [FiltrosCartelera, FormularioPublicacion, FormularioEdicionPublicacion],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <h1>Cartelera</h1>
    <app-formulario-publicacion />
    <app-filtros-cartelera />
    @if (store.cargando()) {
      <p>Cargando…</p>
    } @else if (store.error(); as error) {
      <p role="alert">{{ error.title }}</p>
    } @else if (store.vacia()) {
      <p>No hay publicaciones.</p>
    } @else {
      <ul aria-label="Publicaciones">
        @for (pub of store.publicaciones(); track pub.id) {
          <li>
            <strong>{{ pub.titulo }}</strong>
            <button type="button" (click)="iniciarEdicion(pub)">Editar</button>
            @if (enEdicionId() === pub.id) {
              <app-formulario-edicion-publicacion
                [publicacion]="pub"
                (guardado)="cerrarEdicion()"
                (cancelar)="cerrarEdicion()"
              />
            }
          </li>
        }
      </ul>
    }
  `,
})
export class CarteleraPage implements OnInit {
  protected readonly store = inject(CarteleraStore);
  protected readonly enEdicionId = signal<string | null>(null);

  ngOnInit(): void {
    this.store.cargar();
  }

  protected iniciarEdicion(pub: PublicacionResumen): void {
    this.enEdicionId.set(pub.id);
  }

  protected cerrarEdicion(): void {
    this.enEdicionId.set(null);
  }
}
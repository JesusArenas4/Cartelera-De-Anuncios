import { ChangeDetectionStrategy, Component, OnInit, inject } from '@angular/core';
import { CarteleraStore } from '../../core/estado/cartelera.store';
import { FiltrosCartelera } from './filtros-cartelera';

/** Página de la cartelera. Solo refleja el estado; el listado completo llega con su historia. */
@Component({
  selector: 'app-cartelera-page',
  imports: [FiltrosCartelera],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <h1>Cartelera</h1>
    <app-filtros-cartelera />
    @if (store.cargando()) {
      <p>Cargando…</p>
    } @else if (store.error(); as error) {
      <p role="alert">{{ error.title }}</p>
    } @else if (store.vacia()) {
      <p>No hay publicaciones.</p>
    }
  `,
})
export class CarteleraPage implements OnInit {
  protected readonly store = inject(CarteleraStore);

  ngOnInit(): void {
    this.store.cargar();
  }
}

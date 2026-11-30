import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { CarteleraStore } from '../core/estado/cartelera.store';

/** Indicador del encabezado: cuántas publicaciones tiene cargadas la cartelera. */
@Component({
  selector: 'app-contador-publicaciones',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<span aria-live="polite">{{ store.total() }} publicaciones</span>`,
})
export class ContadorPublicaciones {
  protected readonly store = inject(CarteleraStore);
}

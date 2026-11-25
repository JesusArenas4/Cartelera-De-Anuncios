import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { CarteleraStore } from '../../core/estado/cartelera.store';

/** Controles de filtro. La validez de los valores la decide publicaciones-service. */
@Component({
  selector: 'app-filtros-cartelera',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <form (submit)="aplicar($event, categoria.value, autor.value)">
      <label
        >Categoría <input #categoria name="categoria" [value]="store.filtro().categoria ?? ''"
      /></label>
      <label>Autor <input #autor name="autorId" [value]="store.filtro().autorId ?? ''" /></label>
      <button type="submit">Filtrar</button>
      <button type="button" (click)="categoria.value = ''; autor.value = ''; store.filtrar({})">
        Quitar filtros
      </button>
    </form>
  `,
})
export class FiltrosCartelera {
  protected readonly store = inject(CarteleraStore);

  protected aplicar(evento: Event, categoria: string, autorId: string): void {
    evento.preventDefault();
    this.store.filtrar({ categoria, autorId });
  }
}

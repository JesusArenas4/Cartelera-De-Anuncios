import { ChangeDetectionStrategy, Component, effect, inject, input, signal } from '@angular/core';
import { PublicacionesApi } from '../../core/api/publicaciones.api';

/** Estado de cada imagen: todavía llegando, lista para mostrar o sin poder cargarse. */
type EstadoImagen =
  | { readonly estado: 'cargando' }
  | { readonly estado: 'lista'; readonly url: string }
  | { readonly estado: 'error' };

/**
 * Galería de las imágenes de una publicación (HU-10).
 *
 * Las imágenes no se piden con `<img src>` directo al servicio: el navegador no enviaría el
 * token. Se piden con HttpClient (pasan por el interceptor de sesión) como blob y se muestran con
 * una URL local `blob:`, que se libera al salir de la página o al cambiar de publicación.
 *
 * Si la publicación se oculta, el servicio responde 404 y la imagen se muestra como no disponible
 * sin decir por qué (RQ-01).
 */
@Component({
  selector: 'app-galeria-imagenes',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <ul class="galeria" aria-label="Imágenes de la publicación">
      @for (imagen of imagenes(); track $index) {
        <li>
          @if (imagen.estado === 'lista') {
            <img [src]="imagen.url" [alt]="'Imagen ' + ($index + 1) + ' de ' + imagenes().length" />
          } @else if (imagen.estado === 'error') {
            <p class="no-disponible">Imagen {{ $index + 1 }} no disponible.</p>
          } @else {
            <p>Cargando imagen {{ $index + 1 }}…</p>
          }
        </li>
      }
    </ul>
  `,
  styles: `
    .galeria {
      list-style: none;
      padding: 0;
      display: flex;
      flex-wrap: wrap;
      gap: 0.5rem;
    }
    img {
      max-width: 16rem;
      max-height: 16rem;
      object-fit: contain;
      border-radius: 0.25rem;
    }
  `,
})
export class GaleriaImagenes {
  private readonly api = inject(PublicacionesApi);

  readonly publicacionId = input.required<number>();
  /** Cuántas imágenes tiene la publicación (el largo de `imagenes` en el detalle). */
  readonly cantidad = input.required<number>();

  protected readonly imagenes = signal<readonly EstadoImagen[]>([]);

  constructor() {
    effect((alLimpiar) => {
      const id = this.publicacionId();
      const cantidad = this.cantidad();
      const creadas: string[] = [];
      this.imagenes.set(Array.from({ length: cantidad }, () => ({ estado: 'cargando' as const })));

      const peticiones = Array.from({ length: cantidad }, (_, indice) =>
        this.api.imagen(id, indice).subscribe({
          next: (blob) => {
            const url = URL.createObjectURL(blob);
            creadas.push(url);
            this.cambiar(indice, { estado: 'lista', url });
          },
          error: () => this.cambiar(indice, { estado: 'error' }),
        }),
      );

      alLimpiar(() => {
        peticiones.forEach((peticion) => peticion.unsubscribe());
        creadas.forEach((url) => URL.revokeObjectURL(url));
      });
    });
  }

  private cambiar(indice: number, estado: EstadoImagen): void {
    this.imagenes.update((actuales) =>
      actuales.map((actual, i) => (i === indice ? estado : actual)),
    );
  }
}

import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  inject,
  signal,
} from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ErrorApi, ProblemDetail } from '../../core/api/problema-api';
import {
  CATEGORIAS_PUBLICACION,
  CategoriaPublicacion,
  MAX_IMAGENES_PUBLICACION,
  PublicacionesApi,
  TAMANO_MAXIMO_IMAGEN_BYTES,
} from '../../core/api/publicaciones.api';
import { CarteleraStore } from '../../core/estado/cartelera.store';

interface CampoInvalido {
  readonly campo: string;
  readonly mensaje: string;
}

interface RestriccionVigente {
  readonly motivo: string | null;
  readonly finIso: string;
  readonly fin: string;
}

export interface ImagenSeleccionada {
  readonly archivo: File;
  readonly urlPrevia: string;
}

const TIPOS_IMAGEN_PERMITIDOS = new Set([
  'image/jpeg',
  'image/png',
  'image/webp',
  'image/gif',
]);

const FECHA_FIN = new Intl.DateTimeFormat('es-CO', {
  dateStyle: 'long',
  timeStyle: 'short',
  timeZone: 'America/Bogota',
});

@Component({
  selector: 'app-formulario-publicacion',
  imports: [ReactiveFormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section aria-labelledby="titulo-nuevo-anuncio">
      <h2 id="titulo-nuevo-anuncio">Publicar anuncio</h2>

      <form [formGroup]="formulario" (ngSubmit)="enviar()" novalidate>
        <div>
          <label for="pub-titulo">Título</label>
          <input
            id="pub-titulo"
            type="text"
            formControlName="titulo"
            maxlength="150"
            required
          />
          @if (formulario.controls.titulo.touched && tituloInvalido()) {
            <small>El título es obligatorio (máximo 150 caracteres).</small>
          }
        </div>

        <div>
          <label for="pub-categoria">Categoría</label>
          <select id="pub-categoria" formControlName="categoria">
            @for (cat of categorias; track cat.valor) {
              <option [value]="cat.valor">{{ cat.etiqueta }}</option>
            }
          </select>
        </div>

        <div>
          <label for="pub-cuerpo">Cuerpo</label>
          <textarea id="pub-cuerpo" rows="4" formControlName="cuerpo" required></textarea>
          @if (formulario.controls.cuerpo.touched && cuerpoInvalido()) {
            <small>El cuerpo del anuncio es obligatorio.</small>
          }
        </div>

        <div>
          <label for="pub-imagenes">Imágenes (opcional, máximo {{ maxImagenes }})</label>
          <input
            id="pub-imagenes"
            type="file"
            accept="image/jpeg,image/png,image/webp,image/gif"
            multiple
            [disabled]="imagenes().length >= maxImagenes || enviando()"
            (change)="alSeleccionarImagenes($event)"
          />
          <small>Formatos JPEG, PNG, WEBP o GIF (hasta 5 MB cada una).</small>
          @if (errorImagenes(); as msgImagen) {
            <small role="alert">{{ msgImagen }}</small>
          }

          @if (imagenes().length > 0) {
            <ul aria-label="Vista previa de imágenes seleccionadas">
              @for (item of imagenes(); track item.urlPrevia; let idx = $index) {
                <li>
                  <img
                    [src]="item.urlPrevia"
                    [alt]="'Vista previa de ' + item.archivo.name"
                    width="96"
                    height="96"
                  />
                  <span>{{ item.archivo.name }}</span>
                  <button type="button" (click)="quitarImagen(idx)">Quitar</button>
                </li>
              }
            </ul>
          }
        </div>

        <button type="submit" [disabled]="enviando()">
          {{ enviando() ? 'Publicando…' : 'Publicar' }}
        </button>
      </form>

      @if (error(); as problema) {
        <div role="alert">
          @if (restriccion(); as r) {
            <p>
              No puedes publicar por ahora: tienes una restricción vigente hasta el
              <time [attr.datetime]="r.finIso">{{ r.fin }}</time>.
            </p>
            @if (r.motivo) {
              <p>Motivo: {{ r.motivo }}</p>
            }
          } @else {
            <p>{{ problema.detail ?? problema.title ?? 'No se pudo publicar el anuncio.' }}</p>
          }
          @if (camposInvalidos().length > 0) {
            <ul>
              @for (item of camposInvalidos(); track item.campo) {
                <li>{{ item.campo }}: {{ item.mensaje }}</li>
              }
            </ul>
          }
        </div>
      }

      @if (publicado()) {
        <p role="status">Anuncio publicado correctamente.</p>
      }
    </section>
  `,
})
export class FormularioPublicacion {
  private readonly fb = inject(FormBuilder).nonNullable;
  private readonly api = inject(PublicacionesApi);
  private readonly store = inject(CarteleraStore);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly categorias = CATEGORIAS_PUBLICACION;
  protected readonly maxImagenes = MAX_IMAGENES_PUBLICACION;
  protected readonly enviando = signal(false);
  protected readonly error = signal<ProblemDetail | null>(null);
  protected readonly errorImagenes = signal<string | null>(null);
  protected readonly publicado = signal(false);
  protected readonly imagenes = signal<readonly ImagenSeleccionada[]>([]);

  protected readonly formulario = this.fb.group({
    titulo: ['', [Validators.required, Validators.maxLength(150)]],
    categoria: ['GENERAL' as CategoriaPublicacion, [Validators.required]],
    cuerpo: ['', [Validators.required]],
  });

  constructor() {
    this.destroyRef.onDestroy(() => this.limpiarImagenes());
  }

  protected readonly restriccion = computed<RestriccionVigente | null>(() => {
    const problema = this.error();
    const fin = problema?.['fin'];
    if (problema?.status !== 403 || typeof fin !== 'string' || Number.isNaN(Date.parse(fin))) {
      return null;
    }
    const motivo = problema['motivo'];
    return {
      motivo: typeof motivo === 'string' && motivo.trim() ? motivo : null,
      finIso: fin,
      fin: FECHA_FIN.format(new Date(fin)),
    };
  });

  protected readonly camposInvalidos = computed<readonly CampoInvalido[]>(() => {
    const raw = this.error()?.['campos'];
    return Array.isArray(raw) ? (raw as CampoInvalido[]) : [];
  });

  protected tituloInvalido(): boolean {
    const control = this.formulario.controls.titulo;
    return control.invalid || control.value.trim().length === 0;
  }

  protected cuerpoInvalido(): boolean {
    const control = this.formulario.controls.cuerpo;
    return control.invalid || control.value.trim().length === 0;
  }

  protected alSeleccionarImagenes(evento: Event): void {
    const input = evento.target as HTMLInputElement;
    const seleccionados = Array.from(input.files ?? []);
    input.value = '';
    this.errorImagenes.set(null);

    if (seleccionados.length === 0) {
      return;
    }

    const actuales = this.imagenes();
    if (actuales.length + seleccionados.length > MAX_IMAGENES_PUBLICACION) {
      this.errorImagenes.set(
        `Solo puedes adjuntar hasta ${MAX_IMAGENES_PUBLICACION} imágenes por publicación.`,
      );
      return;
    }

    const nuevas: ImagenSeleccionada[] = [];
    for (const archivo of seleccionados) {
      if (!TIPOS_IMAGEN_PERMITIDOS.has(archivo.type)) {
        this.revocarUrls(nuevas);
        this.errorImagenes.set(
          'Formato no permitido. Usa únicamente imágenes JPEG, PNG, WEBP o GIF.',
        );
        return;
      }
      if (archivo.size === 0 || archivo.size > TAMANO_MAXIMO_IMAGEN_BYTES) {
        this.revocarUrls(nuevas);
        this.errorImagenes.set('Cada imagen debe pesar más de 0 bytes y como máximo 5 MB.');
        return;
      }
      nuevas.push({
        archivo,
        urlPrevia: URL.createObjectURL(archivo),
      });
    }

    this.imagenes.set([...actuales, ...nuevas]);
  }

  protected quitarImagen(indice: number): void {
    this.errorImagenes.set(null);
    const actuales = this.imagenes();
    const eliminada = actuales[indice];
    if (eliminada) {
      URL.revokeObjectURL(eliminada.urlPrevia);
    }
    this.imagenes.set(actuales.filter((_, i) => i !== indice));
  }

  protected enviar(): void {
    this.formulario.markAllAsTouched();
    this.publicado.set(false);
    this.error.set(null);

    if (this.tituloInvalido() || this.cuerpoInvalido() || this.formulario.invalid) {
      return;
    }

    const { titulo, cuerpo, categoria } = this.formulario.getRawValue();
    const archivos = this.imagenes().map((item) => item.archivo);
    this.enviando.set(true);

    this.api
      .crear(
        {
          titulo: titulo.trim(),
          cuerpo: cuerpo.trim(),
          categoria,
        },
        archivos,
      )
      .subscribe({
        next: (creada) => {
          this.store.agregar(creada);
          this.limpiarImagenes();
          this.formulario.reset({
            titulo: '',
            categoria: 'GENERAL',
            cuerpo: '',
          });
          this.enviando.set(false);
          this.publicado.set(true);
        },
        error: (err: unknown) => {
          this.error.set(
            err instanceof ErrorApi ? err.problema : { title: 'Error inesperado', status: 0 },
          );
          this.enviando.set(false);
        },
      });
  }

  private limpiarImagenes(): void {
    this.revocarUrls(this.imagenes());
    this.imagenes.set([]);
    this.errorImagenes.set(null);
  }

  private revocarUrls(items: readonly ImagenSeleccionada[]): void {
    for (const item of items) {
      URL.revokeObjectURL(item.urlPrevia);
    }
  }
}
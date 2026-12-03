import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ErrorApi, ProblemDetail } from '../../core/api/problema-api';
import {
  CATEGORIAS_PUBLICACION,
  CategoriaPublicacion,
  PublicacionesApi,
} from '../../core/api/publicaciones.api';
import { CarteleraStore } from '../../core/estado/cartelera.store';

interface CampoInvalido {
  readonly campo: string;
  readonly mensaje: string;
}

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

        <button type="submit" [disabled]="enviando()">
          {{ enviando() ? 'Publicando…' : 'Publicar' }}
        </button>
      </form>

      @if (error(); as problema) {
        <div role="alert">
          <p>{{ problema.detail ?? problema.title ?? 'No se pudo publicar el anuncio.' }}</p>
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

  protected readonly categorias = CATEGORIAS_PUBLICACION;
  protected readonly enviando = signal(false);
  protected readonly error = signal<ProblemDetail | null>(null);
  protected readonly publicado = signal(false);

  protected readonly formulario = this.fb.group({
    titulo: ['', [Validators.required, Validators.maxLength(150)]],
    categoria: ['GENERAL' as CategoriaPublicacion, [Validators.required]],
    cuerpo: ['', [Validators.required]],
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

  protected enviar(): void {
    this.formulario.markAllAsTouched();
    this.publicado.set(false);
    this.error.set(null);

    if (this.tituloInvalido() || this.cuerpoInvalido() || this.formulario.invalid) {
      return;
    }

    const { titulo, cuerpo, categoria } = this.formulario.getRawValue();
    this.enviando.set(true);

    this.api
      .crear({
        titulo: titulo.trim(),
        cuerpo: cuerpo.trim(),
        categoria,
      })
      .subscribe({
        next: (creada) => {
          this.store.agregar(creada);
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
}
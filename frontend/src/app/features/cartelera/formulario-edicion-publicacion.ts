import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ErrorApi, ProblemDetail } from '../../core/api/problema-api';
import {
  CATEGORIAS_PUBLICACION,
  CategoriaPublicacion,
  PublicacionResumen,
  PublicacionesApi,
} from '../../core/api/publicaciones.api';
import { CarteleraStore } from '../../core/estado/cartelera.store';
import { DialogoJustificacion } from '../../shared/dialogo-justificacion';

interface CampoInvalido {
  readonly campo: string;
  readonly mensaje: string;
}

/**
 * Edita una publicación: el autor la suya (HU-02) o el moderador una ajena (HU-22). En el segundo
 * caso, al guardar se abre el diálogo de justificación y la petición sale solo cuando la escribe.
 */
@Component({
  selector: 'app-formulario-edicion-publicacion',
  imports: [ReactiveFormsModule, DialogoJustificacion],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section aria-labelledby="titulo-editar-anuncio">
      <h3 id="titulo-editar-anuncio">Editar publicación</h3>

      <form [formGroup]="formulario" (ngSubmit)="guardar()" novalidate>
        <div>
          <label for="edit-pub-titulo">Título</label>
          <input
            id="edit-pub-titulo"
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
          <label for="edit-pub-categoria">Categoría</label>
          <select id="edit-pub-categoria" formControlName="categoria">
            @for (cat of categorias; track cat.valor) {
              <option [value]="cat.valor">{{ cat.etiqueta }}</option>
            }
          </select>
        </div>

        <div>
          <label for="edit-pub-cuerpo">Cuerpo</label>
          <textarea id="edit-pub-cuerpo" rows="4" formControlName="cuerpo" required></textarea>
          @if (formulario.controls.cuerpo.touched && cuerpoInvalido()) {
            <small>El cuerpo del anuncio es obligatorio.</small>
          }
        </div>

        @if (pidiendoJustificacion()) {
          <app-dialogo-justificacion
            accion="editar"
            [enviando]="guardando()"
            (confirmado)="enviar($event)"
            (cancelado)="pidiendoJustificacion.set(false)"
          />
        } @else {
          <div>
            <button type="submit" [disabled]="guardando()">
              {{ guardando() ? 'Guardando…' : 'Guardar cambios' }}
            </button>
            <button type="button" (click)="cancelar.emit()" [disabled]="guardando()">
              Cancelar
            </button>
          </div>
        }
      </form>

      @if (error(); as problema) {
        <div role="alert">
          <p>{{ problema.detail ?? problema.title ?? 'No se pudo actualizar la publicación.' }}</p>
          @if (camposInvalidos().length > 0) {
            <ul>
              @for (item of camposInvalidos(); track item.campo) {
                <li>{{ item.campo }}: {{ item.mensaje }}</li>
              }
            </ul>
          }
        </div>
      }
    </section>
  `,
})
export class FormularioEdicionPublicacion implements OnInit {
  private readonly fb = inject(FormBuilder).nonNullable;
  private readonly api = inject(PublicacionesApi);
  private readonly store = inject(CarteleraStore);

  readonly publicacion = input.required<PublicacionResumen>();
  /** Un moderador editando lo ajeno: pide la justificación antes de enviar (HU-22). */
  readonly requiereJustificacion = input(false);
  readonly guardado = output<void>();
  readonly cancelar = output<void>();

  protected readonly categorias = CATEGORIAS_PUBLICACION;
  protected readonly guardando = signal(false);
  protected readonly error = signal<ProblemDetail | null>(null);
  protected readonly pidiendoJustificacion = signal(false);

  protected readonly formulario = this.fb.group({
    titulo: ['', [Validators.required, Validators.maxLength(150)]],
    categoria: ['GENERAL' as CategoriaPublicacion, [Validators.required]],
    cuerpo: ['', [Validators.required]],
  });

  protected readonly camposInvalidos = computed<readonly CampoInvalido[]>(() => {
    const raw = this.error()?.['campos'];
    return Array.isArray(raw) ? (raw as CampoInvalido[]) : [];
  });

  ngOnInit(): void {
    const actual = this.publicacion();
    const categoriaValida = this.categorias.some((c) => c.valor === actual.categoria)
      ? (actual.categoria as CategoriaPublicacion)
      : 'GENERAL';

    this.formulario.reset({
      titulo: actual.titulo,
      categoria: categoriaValida,
      cuerpo: actual.cuerpo ?? '',
    });
  }

  protected tituloInvalido(): boolean {
    const control = this.formulario.controls.titulo;
    return control.invalid || control.value.trim().length === 0;
  }

  protected cuerpoInvalido(): boolean {
    const control = this.formulario.controls.cuerpo;
    return control.invalid || control.value.trim().length === 0;
  }

  protected guardar(): void {
    this.formulario.markAllAsTouched();
    this.error.set(null);

    if (this.tituloInvalido() || this.cuerpoInvalido() || this.formulario.invalid) {
      return;
    }
    if (this.requiereJustificacion()) {
      this.pidiendoJustificacion.set(true);
      return;
    }
    this.enviar();
  }

  protected enviar(justificacion?: string): void {
    const { titulo, cuerpo, categoria } = this.formulario.getRawValue();
    this.guardando.set(true);
    this.error.set(null);

    this.api
      .editar(this.publicacion().id, {
        titulo: titulo.trim(),
        cuerpo: cuerpo.trim(),
        categoria,
        ...(justificacion === undefined ? {} : { justificacion }),
      })
      .subscribe({
        next: (actualizada) => {
          this.store.actualizar(actualizada);
          this.guardando.set(false);
          this.pidiendoJustificacion.set(false);
          this.guardado.emit();
        },
        error: (err: unknown) => {
          this.error.set(
            err instanceof ErrorApi ? err.problema : { title: 'Error inesperado', status: 0 },
          );
          this.guardando.set(false);
        },
      });
  }
}

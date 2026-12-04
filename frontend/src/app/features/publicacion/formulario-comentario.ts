import {
  ChangeDetectionStrategy,
  Component,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ErrorApi, ProblemDetail } from '../../core/api/problema-api';
import {
  Comentario,
  LARGO_MAXIMO_COMENTARIO,
  PublicacionesApi,
} from '../../core/api/publicaciones.api';

/**
 * Formulario para comentar una publicación (HU-12). Solo envía el texto: el autor lo toma el
 * servicio del token. Avisa con `comentado` para que la lista lo muestre sin recargar.
 */
@Component({
  selector: 'app-formulario-comentario',
  imports: [ReactiveFormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <form [formGroup]="formulario" (ngSubmit)="enviar()" novalidate>
      <label for="comentario-texto">Comentario</label>
      <textarea
        id="comentario-texto"
        rows="3"
        formControlName="texto"
        [attr.maxlength]="largoMaximo"
        required
      ></textarea>
      @if (formulario.controls.texto.touched && textoVacio()) {
        <small>Escriba un comentario.</small>
      }
      <button type="submit" [disabled]="enviando()">
        {{ enviando() ? 'Enviando…' : 'Comentar' }}
      </button>
    </form>
    @if (error(); as problema) {
      <p role="alert">{{ problema.detail ?? problema.title ?? 'No se pudo comentar.' }}</p>
    }
    @if (comentadoOk()) {
      <p role="status">Comentario publicado.</p>
    }
  `,
})
export class FormularioComentario {
  private readonly api = inject(PublicacionesApi);

  readonly publicacionId = input.required<number>();
  readonly comentado = output<Comentario>();

  protected readonly largoMaximo = LARGO_MAXIMO_COMENTARIO;
  protected readonly enviando = signal(false);
  protected readonly error = signal<ProblemDetail | null>(null);
  protected readonly comentadoOk = signal(false);

  protected readonly formulario = inject(FormBuilder).nonNullable.group({
    texto: ['', [Validators.required, Validators.maxLength(LARGO_MAXIMO_COMENTARIO)]],
  });

  protected textoVacio(): boolean {
    return this.formulario.controls.texto.value.trim().length === 0;
  }

  protected enviar(): void {
    this.formulario.markAllAsTouched();
    this.error.set(null);
    this.comentadoOk.set(false);
    if (this.textoVacio() || this.formulario.invalid) return;

    this.enviando.set(true);
    this.api.comentar(this.publicacionId(), this.formulario.getRawValue().texto.trim()).subscribe({
      next: (comentario) => {
        this.formulario.reset({ texto: '' });
        this.enviando.set(false);
        this.comentadoOk.set(true);
        this.comentado.emit(comentario);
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

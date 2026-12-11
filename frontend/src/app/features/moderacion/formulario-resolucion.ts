import { ChangeDetectionStrategy, Component, inject, input, output, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { DecisionCaso, ModeracionApi, Resolucion } from '../../core/api/moderacion.api';
import { ErrorApi, ProblemDetail } from '../../core/api/problema-api';

/** Mismo límite que el backend (Resolucion.LONGITUD_MAXIMA_JUSTIFICACION). */
export const LONGITUD_MAXIMA_JUSTIFICACION = 1000;

/**
 * Resolver un caso con justificación: cerrarlo sin acción (HU-17) u ocultar la publicación (HU-18).
 *
 * La interfaz exige la justificación para ahorrar un viaje, pero quien decide es el backend: un
 * 400, un 409 (otro moderador lo resolvió antes) o un 403 se muestran con el detalle que mandó.
 */
@Component({
  selector: 'app-formulario-resolucion',
  imports: [ReactiveFormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section aria-labelledby="titulo-resolver">
      <h2 id="titulo-resolver">Resolver el caso</h2>

      <form [formGroup]="formulario" (ngSubmit)="enviar()" novalidate>
        <fieldset>
          <legend>Decisión</legend>
          <label>
            <input type="radio" formControlName="decision" value="SIN_ACCION" />
            Sin acción
          </label>
          <label>
            <input type="radio" formControlName="decision" value="OCULTAR_PUBLICACION" />
            Ocultar la publicación
          </label>
          @if (formulario.controls.decision.value === 'OCULTAR_PUBLICACION') {
            <small class="ayuda">Deja de verse en la cartelera, pero no se borra.</small>
          }
        </fieldset>

        <label for="res-justificacion">Justificación</label>
        <textarea
          id="res-justificacion"
          rows="4"
          formControlName="justificacion"
          [attr.maxlength]="maximo"
          required
        ></textarea>
        <small>{{ formulario.controls.justificacion.value.length }}/{{ maximo }}</small>
        @if (formulario.controls.justificacion.touched && justificacionVacia()) {
          <small class="aviso">Escribe por qué tomas esta decisión.</small>
        }

        <button type="submit" [disabled]="enviando()">
          {{ enviando() ? 'Resolviendo…' : textoBoton() }}
        </button>
      </form>

      @if (error(); as problema) {
        <p role="alert">
          {{ problema.detail ?? problema.title ?? 'No se pudo resolver el caso.' }}
        </p>
      }
    </section>
  `,
  styles: `
    fieldset label,
    .ayuda {
      display: block;
    }
    textarea {
      display: block;
      width: 100%;
    }
    .aviso {
      color: #a00;
      display: block;
    }
  `,
})
export class FormularioResolucion {
  private readonly api = inject(ModeracionApi);
  private readonly fb = inject(FormBuilder).nonNullable;

  readonly casoId = input.required<number>();
  readonly resuelto = output<Resolucion>();

  protected readonly maximo = LONGITUD_MAXIMA_JUSTIFICACION;
  protected readonly enviando = signal(false);
  protected readonly error = signal<ProblemDetail | null>(null);

  protected readonly formulario = this.fb.group({
    decision: this.fb.control<DecisionCaso>('SIN_ACCION'),
    justificacion: ['', [Validators.required, Validators.maxLength(LONGITUD_MAXIMA_JUSTIFICACION)]],
  });

  protected textoBoton(): string {
    return this.formulario.controls.decision.value === 'OCULTAR_PUBLICACION'
      ? 'Ocultar y cerrar el caso'
      : 'Cerrar sin acción';
  }

  protected justificacionVacia(): boolean {
    return this.formulario.controls.justificacion.value.trim().length === 0;
  }

  protected enviar(): void {
    this.formulario.markAllAsTouched();
    this.error.set(null);
    if (this.justificacionVacia() || this.formulario.invalid) {
      return;
    }

    this.enviando.set(true);
    this.api
      .resolverCaso(this.casoId(), {
        decision: this.formulario.controls.decision.value,
        justificacion: this.formulario.controls.justificacion.value.trim(),
      })
      .subscribe({
        next: (resolucion) => {
          this.enviando.set(false);
          this.resuelto.emit(resolucion);
        },
        error: (err: unknown) => {
          this.enviando.set(false);
          this.error.set(
            err instanceof ErrorApi ? err.problema : { title: 'Error inesperado', status: 0 },
          );
        },
      });
  }
}

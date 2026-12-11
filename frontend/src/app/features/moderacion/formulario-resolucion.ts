import { ChangeDetectionStrategy, Component, inject, input, output, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { DecisionCaso, ModeracionApi, Resolucion, ResolverCaso } from '../../core/api/moderacion.api';
import { ErrorApi, ProblemDetail } from '../../core/api/problema-api';

/** Mismo límite que el backend (Resolucion.LONGITUD_MAXIMA_JUSTIFICACION). */
export const LONGITUD_MAXIMA_JUSTIFICACION = 1000;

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
          <label>
            <input type="radio" formControlName="decision" value="RESTRINGIR_AUTOR" />
            Restringir al autor
          </label>
          @if (esRestriccion()) {
            <small class="ayuda">Impide al autor publicar hasta la fecha de fin indicada.</small>
          }
        </fieldset>

        @if (esRestriccion()) {
          <label for="res-fecha-fin">Restringir hasta</label>
          <input
            id="res-fecha-fin"
            type="datetime-local"
            formControlName="fechaFin"
            required
          />
          @if (formulario.controls.fechaFin.touched && fechaFinInvalida()) {
            <small class="aviso">Indica una fecha y hora futura.</small>
          }
        }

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
    .ayuda,
    input[type='datetime-local'] {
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
    fechaFin: [''],
  });

  protected esRestriccion(): boolean {
    return this.formulario.controls.decision.value === 'RESTRINGIR_AUTOR';
  }

  protected textoBoton(): string {
    switch (this.formulario.controls.decision.value) {
      case 'OCULTAR_PUBLICACION':
        return 'Ocultar y cerrar el caso';
      case 'RESTRINGIR_AUTOR':
        return 'Restringir y cerrar el caso';
      default:
        return 'Cerrar sin acción';
    }
  }

  protected justificacionVacia(): boolean {
    return this.formulario.controls.justificacion.value.trim().length === 0;
  }

  protected fechaFinInvalida(): boolean {
    if (!this.esRestriccion()) return false;
    const valor = this.formulario.controls.fechaFin.value.trim();
    if (!valor) return true;
    const fecha = new Date(valor);
    return Number.isNaN(fecha.getTime()) || fecha.getTime() <= Date.now();
  }

  protected enviar(): void {
    this.formulario.markAllAsTouched();
    this.error.set(null);
    if (this.justificacionVacia() || this.fechaFinInvalida() || this.formulario.invalid) {
      return;
    }

    const pedido: ResolverCaso = {
      decision: this.formulario.controls.decision.value,
      justificacion: this.formulario.controls.justificacion.value.trim(),
      ...(this.esRestriccion()
        ? { fechaFin: new Date(this.formulario.controls.fechaFin.value).toISOString() }
        : {}),
    };

    this.enviando.set(true);
    this.api.resolverCaso(this.casoId(), pedido).subscribe({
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
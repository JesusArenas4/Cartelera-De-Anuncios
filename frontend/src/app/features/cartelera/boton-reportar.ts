import { ChangeDetectionStrategy, Component, computed, inject, input, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ErrorApi, ProblemDetail } from '../../core/api/problema-api';
import { PublicacionesApi } from '../../core/api/publicaciones.api';

type Fase = 'cerrado' | 'abierto' | 'enviado';

/** Máximo de caracteres del motivo; el backend rechaza más de 500. */
export const MOTIVO_MAXIMO = 500;

/**
 * Botón "Reportar" de una publicación (HU-07): pide el motivo y confirma al enviar.
 *
 * No decide si la publicación es propia: el padre pasa {@link esPropia} cuando conoce al usuario.
 * Aunque no lo sepa, el backend manda: reportar la propia responde 400 y aquí se muestra su detalle.
 */
@Component({
  selector: 'app-boton-reportar',
  imports: [ReactiveFormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (!esPropia()) {
      <div class="reporte">
        @if (fase() === 'enviado') {
          <p role="status">Reporte enviado. Un moderador lo revisará.</p>
        } @else if (fase() === 'cerrado') {
          <button type="button" (click)="abrir()">Reportar</button>
        } @else {
          <form [formGroup]="formulario" (ngSubmit)="enviar()" novalidate>
            <label [attr.for]="idMotivo()">Motivo del reporte</label>
            <textarea
              [id]="idMotivo()"
              rows="3"
              [attr.maxlength]="motivoMaximo"
              formControlName="motivo"
              required
            ></textarea>
            @if (formulario.controls.motivo.touched && motivoInvalido()) {
              <small>Indique el motivo del reporte (máximo {{ motivoMaximo }} caracteres).</small>
            }
            <button type="submit" [disabled]="enviando()">
              {{ enviando() ? 'Enviando…' : 'Enviar reporte' }}
            </button>
            <button type="button" (click)="cancelar()" [disabled]="enviando()">Cancelar</button>
          </form>
          @if (error(); as problema) {
            <p role="alert">
              {{ problema.detail ?? problema.title ?? 'No se pudo enviar el reporte.' }}
            </p>
          }
        }
      </div>
    }
  `,
})
export class BotonReportar {
  private readonly fb = inject(FormBuilder).nonNullable;
  private readonly api = inject(PublicacionesApi);

  readonly publicacionId = input.required<string | number>();
  readonly esPropia = input(false);

  protected readonly motivoMaximo = MOTIVO_MAXIMO;
  protected readonly fase = signal<Fase>('cerrado');
  protected readonly enviando = signal(false);
  protected readonly error = signal<ProblemDetail | null>(null);
  protected readonly idMotivo = computed(() => `reporte-motivo-${this.publicacionId()}`);

  protected readonly formulario = this.fb.group({
    motivo: ['', [Validators.required, Validators.maxLength(MOTIVO_MAXIMO)]],
  });

  protected motivoInvalido(): boolean {
    const control = this.formulario.controls.motivo;
    return control.invalid || control.value.trim().length === 0;
  }

  protected abrir(): void {
    this.error.set(null);
    this.fase.set('abierto');
  }

  protected cancelar(): void {
    this.formulario.reset({ motivo: '' });
    this.error.set(null);
    this.fase.set('cerrado');
  }

  protected enviar(): void {
    this.formulario.markAllAsTouched();
    this.error.set(null);
    if (this.motivoInvalido()) {
      return;
    }

    this.enviando.set(true);
    this.api.reportar(this.publicacionId(), this.formulario.getRawValue().motivo.trim()).subscribe({
      next: () => {
        this.enviando.set(false);
        this.fase.set('enviado');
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

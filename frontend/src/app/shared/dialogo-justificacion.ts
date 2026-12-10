import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  afterNextRender,
  input,
  output,
  signal,
  viewChild,
} from '@angular/core';

/** El mismo tope que guarda el servicio (IntervencionModerador.LARGO_MAXIMO_JUSTIFICACION). */
export const LARGO_MAXIMO_JUSTIFICACION = 1000;

/**
 * Pide al moderador el porqué antes de editar o borrar contenido ajeno (HU-22).
 *
 * No envía nada: emite la justificación ya recortada y quien lo usa hace la petición. Que la
 * justificación sea obligatoria lo decide el servicio (400 sin ella); aquí solo se evita mandarla
 * vacía.
 */
@Component({
  selector: 'app-dialogo-justificacion',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div role="dialog" aria-labelledby="titulo-justificacion" class="dialogo">
      <p id="titulo-justificacion">
        <strong>Vas a {{ accion() }} contenido de otra persona.</strong>
        Escribe por qué; quedará registrado con tu usuario y la fecha.
      </p>
      <label for="justificacion">Justificación</label>
      <textarea
        #campo
        id="justificacion"
        rows="3"
        [attr.maxlength]="largoMaximo"
        [value]="texto()"
        (input)="escribir($event)"
        [disabled]="enviando()"
      ></textarea>
      <small>{{ texto().length }}/{{ largoMaximo }}</small>
      @if (intentoVacio()) {
        <p role="alert">La justificación es obligatoria.</p>
      }
      <div class="botones">
        <button type="button" (click)="confirmar()" [disabled]="enviando()">
          {{ enviando() ? 'Enviando…' : 'Confirmar y ' + accion() }}
        </button>
        <button type="button" (click)="cancelado.emit()" [disabled]="enviando()">Cancelar</button>
      </div>
    </div>
  `,
  styles: `
    .dialogo {
      border: 1px solid currentColor;
      border-radius: 0.5rem;
      padding: 0.75rem;
      margin-block: 0.5rem;
    }
    textarea {
      display: block;
      width: 100%;
    }
    .botones {
      display: flex;
      gap: 0.5rem;
      margin-top: 0.5rem;
    }
  `,
})
export class DialogoJustificacion {
  /** El verbo de la acción, en infinitivo: "editar", "eliminar". */
  readonly accion = input.required<string>();
  readonly enviando = input(false);
  readonly confirmado = output<string>();
  readonly cancelado = output<void>();

  protected readonly largoMaximo = LARGO_MAXIMO_JUSTIFICACION;
  protected readonly texto = signal('');
  protected readonly intentoVacio = signal(false);
  private readonly campo = viewChild.required<ElementRef<HTMLTextAreaElement>>('campo');

  constructor() {
    afterNextRender(() => this.campo().nativeElement.focus());
  }

  protected escribir(evento: Event): void {
    this.texto.set((evento.target as HTMLTextAreaElement).value);
    this.intentoVacio.set(false);
  }

  protected confirmar(): void {
    const justificacion = this.texto().trim();
    if (justificacion.length === 0) {
      this.intentoVacio.set(true);
      return;
    }
    this.confirmado.emit(justificacion);
  }
}

import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ModeracionApi, RegistroDecisiones } from '../../core/api/moderacion.api';
import { ErrorApi, ProblemDetail } from '../../core/api/problema-api';

/** Cuántas decisiones se piden por página. */
export const TAMANO_PAGINA_REGISTRO = 20;

/**
 * Registro de decisiones (HU-20, RF-10): qué se decidió, quién, por qué, cuándo y sobre qué caso,
 * de la más reciente a la más antigua. Es de solo lectura: no hay ningún control para editar ni
 * borrar una decisión, porque el backend tampoco lo permite.
 */
@Component({
  selector: 'app-registro-decisiones-page',
  imports: [DatePipe, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <p><a routerLink="/moderacion">← Volver a la cola</a></p>
    <h1>Registro de decisiones</h1>

    @if (error(); as problema) {
      <p role="alert">
        {{ problema.detail ?? problema.title ?? 'No se pudo cargar el registro.' }}
      </p>
    } @else if (registro(); as pagina) {
      <p class="total" role="status">
        {{ pagina.total }}
        {{ pagina.total === 1 ? 'decisión registrada' : 'decisiones registradas' }}
      </p>

      @if (pagina.elementos.length === 0) {
        <p>Todavía no hay decisiones.</p>
      } @else {
        <table>
          <caption>
            Decisiones, de la más reciente a la más antigua
          </caption>
          <thead>
            <tr>
              <th scope="col">Fecha</th>
              <th scope="col">Moderador</th>
              <th scope="col">Decisión</th>
              <th scope="col">Justificación</th>
              <th scope="col">Caso</th>
            </tr>
          </thead>
          <tbody>
            @for (decision of pagina.elementos; track decision.id) {
              <tr class="decision">
                <td>
                  <time [attr.datetime]="decision.fecha">{{ decision.fecha | date: 'short' }}</time>
                </td>
                <td class="moderador">{{ decision.moderadorId }}</td>
                <td class="tipo">{{ etiqueta(decision.decision) }}</td>
                <td class="justificacion">{{ decision.justificacion }}</td>
                <td>
                  <a [routerLink]="['/moderacion/casos', decision.casoId]"
                    >Caso #{{ decision.casoId }}</a
                  >
                  <small> · publicación #{{ decision.publicacionId }}</small>
                </td>
              </tr>
            }
          </tbody>
        </table>
      }

      @if (pagina.pagina > 0 || pagina.hayMas) {
        <nav aria-label="Páginas del registro">
          <button type="button" (click)="ir(pagina.pagina - 1)" [disabled]="pagina.pagina === 0">
            Anterior
          </button>
          <span>Página {{ pagina.pagina + 1 }}</span>
          <button type="button" (click)="ir(pagina.pagina + 1)" [disabled]="!pagina.hayMas">
            Siguiente
          </button>
        </nav>
      }
    } @else {
      <p>Cargando registro…</p>
    }
  `,
  styles: `
    table {
      border-collapse: collapse;
      width: 100%;
    }
    th,
    td {
      border-bottom: 1px solid #d0d0d0;
      padding: 0.4rem;
      text-align: left;
      vertical-align: top;
    }
    caption {
      text-align: left;
      font-size: 0.875rem;
      color: #555;
    }
    .justificacion {
      white-space: pre-wrap;
    }
  `,
})
export class RegistroDecisionesPage {
  private readonly api = inject(ModeracionApi);

  protected readonly registro = signal<RegistroDecisiones | null>(null);
  protected readonly error = signal<ProblemDetail | null>(null);

  constructor() {
    this.ir(0);
  }

  protected ir(pagina: number): void {
    this.api.registroDecisiones(pagina, TAMANO_PAGINA_REGISTRO).subscribe({
      next: (registro) => {
        this.error.set(null);
        this.registro.set(registro);
      },
      error: (error: unknown) =>
        this.error.set(
          error instanceof ErrorApi ? error.problema : { title: 'Error inesperado', status: 0 },
        ),
    });
  }

  protected etiqueta(decision: string): string {
    return decision === 'SIN_ACCION' ? 'Sin acción' : decision;
  }
}

import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, DestroyRef, OnInit, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ColaModeracionStore } from '../../core/estado/cola-moderacion.store';

/**
 * Cola de casos pendientes (HU-15): del más antiguo al más reciente, con el contador de
 * pendientes que se actualiza solo. Si quien entra no es moderador, el backend responde 403 y
 * aquí se muestra su detalle: la interfaz no decide quién puede ver la cola.
 */
@Component({
  selector: 'app-moderacion-page',
  imports: [DatePipe, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <h1>Moderación</h1>
    <p><a routerLink="/moderacion/decisiones">Ver el registro de decisiones</a></p>
    <a routerLink="/moderacion/resumen">Ver resumen</a>

    <p class="contador" role="status" aria-live="polite">
      {{ store.totalPendientes() }}
      {{ store.totalPendientes() === 1 ? 'caso pendiente' : 'casos pendientes' }}
    </p>

    @if (store.error(); as problema) {
      <p role="alert">{{ problema.detail ?? problema.title ?? 'No se pudo cargar la cola.' }}</p>
    }

    @if (store.cargando()) {
      <p>Cargando casos…</p>
    } @else if (store.vacia()) {
      <p>No hay casos pendientes.</p>
    } @else {
      <ol class="cola" aria-label="Casos pendientes, del más antiguo al más reciente">
        @for (caso of store.casos(); track caso.id) {
          <li class="caso">
            <header>
              <strong>
                <a [routerLink]="['/moderacion/casos', caso.id]"
                  >Publicación #{{ caso.publicacionId }}</a
                >
              </strong>
              <small>
                Abierto {{ caso.creadoEn | date: 'short' }} · autor {{ caso.autorId }}
              </small>
            </header>
            <pre class="texto">{{ caso.texto }}</pre>
            @if (caso.evidencias.length > 0) {
              <p>
                Señalado por regla:
                @for (evidencia of caso.evidencias; track $index) {
                  <span class="evidencia">
                    «{{ evidencia.termino }}»
                    @if (evidencia.categoriaSenal) {
                      ({{ evidencia.categoriaSenal }})
                    }
                  </span>
                }
              </p>
            }
            @if (caso.cantidadReportes > 0) {
              <p>
                {{ caso.cantidadReportes }}
                {{ caso.cantidadReportes === 1 ? 'reporte' : 'reportes' }}:
              </p>
              <ul class="motivos">
                @for (reporte of caso.reportes; track $index) {
                  <li>{{ reporte.motivo }}</li>
                }
              </ul>
            }
          </li>
        }
      </ol>
    }

    @if (store.hayAnterior() || store.hayMas()) {
      <nav aria-label="Páginas de la cola">
        <button type="button" (click)="store.anterior()" [disabled]="!store.hayAnterior()">
          Anterior
        </button>
        <span>Página {{ store.pagina() + 1 }}</span>
        <button type="button" (click)="store.siguiente()" [disabled]="!store.hayMas()">
          Siguiente
        </button>
      </nav>
    }
  `,
  styles: `
    .cola {
      padding-left: 1.25rem;
    }
    .caso {
      border: 1px solid #d0d0d0;
      border-radius: 4px;
      padding: 0.75rem;
      margin-bottom: 0.75rem;
    }
    .caso header {
      display: flex;
      justify-content: space-between;
      gap: 1rem;
    }
    .texto {
      white-space: pre-wrap;
      font-family: inherit;
      background: #f6f6f6;
      padding: 0.5rem;
    }
    .evidencia {
      margin-right: 0.5rem;
    }
    .contador {
      font-weight: 600;
    }
  `,
})
export class ModeracionPage implements OnInit {
  protected readonly store = inject(ColaModeracionStore);
  private readonly destroyRef = inject(DestroyRef);

  ngOnInit(): void {
    this.store.iniciarSondeo();
    // Al salir de la página se deja de consultar.
    this.destroyRef.onDestroy(() => this.store.detenerSondeo());
  }
}

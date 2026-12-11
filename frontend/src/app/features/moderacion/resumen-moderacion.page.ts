import { DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ModeracionApi, ResumenModeracion } from '../../core/api/moderacion.api';
import { ErrorApi, ProblemDetail } from '../../core/api/problema-api';

@Component({
  selector: 'app-resumen-moderacion-page',
  imports: [DecimalPipe, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <header class="encabezado">
      <h1>Resumen de moderación</h1>
      <a routerLink="/moderacion">Volver a la cola</a>
    </header>

    @if (error(); as problema) {
      <p role="alert">{{ problema.detail ?? problema.title ?? 'No se pudo cargar el resumen.' }}</p>
    }

    @if (cargando()) {
      <p>Cargando resumen…</p>
    } @else if (resumen(); as r) {
      <section class="tarjetas" aria-label="Indicadores de moderación">
        <article class="tarjeta">
          <span class="etiqueta">Total de casos</span>
          <strong class="valor">{{ r.totalCasos }}</strong>
        </article>
        <article class="tarjeta">
          <span class="etiqueta">Pendientes</span>
          <strong class="valor">{{ r.pendientes }}</strong>
        </article>
        <article class="tarjeta">
          <span class="etiqueta">Resueltos</span>
          <strong class="valor">{{ r.resueltos }}</strong>
        </article>
        <article class="tarjeta">
          <span class="etiqueta">Decisiones registradas</span>
          <strong class="valor">{{ r.totalDecisiones }}</strong>
        </article>
        <article class="tarjeta">
          <span class="etiqueta">Tiempo promedio de resolución</span>
          <strong class="valor">
            {{ r.tiempoPromedioResolucionMinutos | number: '1.0-2' }} min
          </strong>
        </article>
      </section>

      <section class="grafica" aria-labelledby="titulo-motivos">
        <h2 id="titulo-motivos">Casos por motivo</h2>
        @if (r.porMotivo.length === 0) {
          <p>No hay casos con motivos registrados.</p>
        } @else {
          <ul class="barras">
            @for (item of r.porMotivo; track item.motivo) {
              <li class="fila-barra">
                <span class="nombre-motivo">{{ item.motivo }}</span>
                <div class="pista" aria-hidden="true">
                  <div class="relleno" [style.width.%]="porcentaje(item.cantidad)"></div>
                </div>
                <strong class="conteo">{{ item.cantidad }}</strong>
              </li>
            }
          </ul>
        }
      </section>
    }
  `,
  styles: `
    .encabezado {
      display: flex;
      justify-content: space-between;
      align-items: baseline;
      gap: 1rem;
    }
    .tarjetas {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(160px, 1fr));
      gap: 0.75rem;
      margin: 1rem 0 1.5rem;
    }
    .tarjeta {
      border: 1px solid #d0d0d0;
      border-radius: 4px;
      padding: 0.75rem;
      display: flex;
      flex-direction: column;
      gap: 0.25rem;
    }
    .etiqueta {
      font-size: 0.875rem;
      color: #555;
    }
    .valor {
      font-size: 1.5rem;
    }
    .barras {
      list-style: none;
      padding: 0;
      margin: 0;
      display: flex;
      flex-direction: column;
      gap: 0.5rem;
    }
    .fila-barra {
      display: grid;
      grid-template-columns: minmax(120px, 220px) 1fr auto;
      align-items: center;
      gap: 0.75rem;
    }
    .pista {
      background: #eee;
      border-radius: 4px;
      height: 1rem;
      overflow: hidden;
    }
    .relleno {
      background: #2b6cb0;
      height: 100%;
    }
  `,
})
export class ResumenModeracionPage implements OnInit {
  private readonly api = inject(ModeracionApi);

  protected readonly cargando = signal(true);
  protected readonly resumen = signal<ResumenModeracion | null>(null);
  protected readonly error = signal<ProblemDetail | null>(null);

  private readonly maximoMotivo = computed(() => {
    const items = this.resumen()?.porMotivo ?? [];
    return items.reduce((max, item) => Math.max(max, item.cantidad), 0);
  });

  ngOnInit(): void {
    this.api.resumen().subscribe({
      next: (datos) => {
        this.resumen.set(datos);
        this.cargando.set(false);
      },
      error: (err: unknown) => {
        this.error.set(
          err instanceof ErrorApi ? err.problema : { title: 'Error inesperado', status: 0 },
        );
        this.cargando.set(false);
      },
    });
  }

  protected porcentaje(cantidad: number): number {
    const max = this.maximoMotivo();
    return max > 0 ? Math.round((cantidad / max) * 100) : 0;
  }
}
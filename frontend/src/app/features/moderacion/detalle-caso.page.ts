import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import {
  DetalleCaso,
  EvidenciaDeCaso,
  ModeracionApi,
  Resolucion,
} from '../../core/api/moderacion.api';
import { ErrorApi, ProblemDetail } from '../../core/api/problema-api';
import { FormularioResolucion } from './formulario-resolucion';

/** Un pedazo del texto del caso: texto normal o un término que marcó una regla. */
export interface Tramo {
  readonly texto: string;
  readonly evidencia?: EvidenciaDeCaso;
}

/**
 * Parte el texto en tramos para resaltar cada término en la posición que dio el motor de marcado.
 *
 * Las posiciones vienen del backend sobre el mismo texto copiado (índices UTF-16, igual que en JS).
 * Se ignora una evidencia que se sale del texto o que se solapa con una anterior: el texto se
 * muestra completo y una sola vez, aunque una posición venga mal.
 */
export function tramosDelTexto(texto: string, evidencias: readonly EvidenciaDeCaso[]): Tramo[] {
  const ordenadas = [...evidencias].sort((a, b) => a.inicio - b.inicio || a.fin - b.fin);
  const tramos: Tramo[] = [];
  let cursor = 0;
  for (const evidencia of ordenadas) {
    const valida =
      evidencia.inicio >= cursor &&
      evidencia.fin <= texto.length &&
      evidencia.fin > evidencia.inicio;
    if (!valida) continue;
    if (evidencia.inicio > cursor) tramos.push({ texto: texto.slice(cursor, evidencia.inicio) });
    tramos.push({ texto: texto.slice(evidencia.inicio, evidencia.fin), evidencia });
    cursor = evidencia.fin;
  }
  if (cursor < texto.length) tramos.push({ texto: texto.slice(cursor) });
  return tramos;
}

/**
 * Detalle de un caso (HU-16): el texto con los términos resaltados, los motivos de reporte y
 * quién reportó, juntos para decidir con fundamento. Si el caso no existe (404) o quien entra no
 * es moderador (403), se muestra el detalle del ProblemDetail: decide el backend, no la interfaz.
 */
@Component({
  selector: 'app-detalle-caso-page',
  imports: [DatePipe, RouterLink, FormularioResolucion],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <p><a routerLink="/moderacion">← Volver a la cola</a></p>

    @if (error(); as problema) {
      <p role="alert">{{ problema.detail ?? problema.title ?? 'No se pudo cargar el caso.' }}</p>
    } @else if (caso(); as caso) {
      <h1>Caso #{{ caso.id }} · Publicación #{{ caso.publicacionId }}</h1>
      <p class="meta">
        Abierto {{ caso.creadoEn | date: 'short' }} · autor {{ caso.autorId }} ·
        {{ caso.estado === 'PENDIENTE' ? 'Pendiente' : 'Resuelto' }}
      </p>

      <section aria-labelledby="titulo-texto">
        <h2 id="titulo-texto">Texto</h2>
        <pre
          class="texto"
        >@for (tramo of tramos(); track $index) {@if (tramo.evidencia; as evidencia) {<mark [title]="evidencia.categoriaSenal ?? evidencia.termino">{{ tramo.texto }}</mark>} @else {<span>{{ tramo.texto }}</span>}}</pre>
      </section>

      <section aria-labelledby="titulo-terminos">
        <h2 id="titulo-terminos">Términos marcados</h2>
        @if (caso.evidencias.length === 0) {
          <p>Ninguna regla marcó este texto.</p>
        } @else {
          <ul class="terminos">
            @for (evidencia of caso.evidencias; track $index) {
              <li>
                «{{ evidencia.termino }}»
                @if (evidencia.categoriaSenal) {
                  ({{ evidencia.categoriaSenal }})
                }
                · posición {{ evidencia.inicio }}–{{ evidencia.fin }}
              </li>
            }
          </ul>
        }
      </section>

      <section aria-labelledby="titulo-reportes">
        <h2 id="titulo-reportes">Reportes ({{ caso.cantidadReportes }})</h2>
        @if (caso.reportes.length === 0) {
          <p>Nadie ha reportado esta publicación.</p>
        } @else {
          <ul class="reportes">
            @for (reporte of caso.reportes; track $index) {
              <li>
                <strong class="reportante">{{ reporte.reportanteId }}</strong>
                <small>{{ reporte.reportadoEn | date: 'short' }}</small>
                <p class="motivo">{{ reporte.motivo }}</p>
              </li>
            }
          </ul>
        }
      </section>

      @if (resolucion(); as decision) {
        <p role="status" class="resuelto">
          @if (decision.decision === 'OCULTAR_PUBLICACION') {
            Publicación ocultada y caso cerrado
          } @else {
            Caso cerrado sin acción
          }
          el {{ decision.fecha | date: 'short' }}. Justificación: {{ decision.justificacion }}
        </p>
      } @else if (caso.estado === 'PENDIENTE') {
        <app-formulario-resolucion [casoId]="caso.id" (resuelto)="alResolver($event)" />
      }
    } @else {
      <p>Cargando caso…</p>
    }
  `,
  styles: `
    .texto {
      white-space: pre-wrap;
      font-family: inherit;
      background: #f6f6f6;
      padding: 0.5rem;
    }
    mark {
      background: #ffe08a;
      font-weight: 600;
    }
    .meta {
      color: #555;
    }
    .reportes li {
      margin-bottom: 0.5rem;
    }
    .reportante {
      margin-right: 0.5rem;
    }
    .motivo {
      margin: 0.25rem 0 0;
    }
    .resuelto {
      background: #e7f5e7;
      padding: 0.5rem;
    }
  `,
})
export class DetalleCasoPage {
  private readonly api = inject(ModeracionApi);
  private readonly ruta = inject(ActivatedRoute);

  protected readonly caso = signal<DetalleCaso | null>(null);
  protected readonly error = signal<ProblemDetail | null>(null);
  /** La decisión recién tomada (HU-17): el caso ya salió de la cola. */
  protected readonly resolucion = signal<Resolucion | null>(null);
  protected readonly tramos = computed(() => {
    const caso = this.caso();
    return caso ? tramosDelTexto(caso.texto, caso.evidencias) : [];
  });

  constructor() {
    const id = Number(this.ruta.snapshot.paramMap.get('id'));
    if (!Number.isInteger(id) || id <= 0) {
      this.error.set({
        title: 'Caso inválido',
        detail: 'El identificador del caso no es válido.',
        status: 400,
      });
      return;
    }
    this.api.detalleCaso(id).subscribe({
      next: (caso) => this.caso.set(caso),
      error: (error: unknown) =>
        this.error.set(
          error instanceof ErrorApi ? error.problema : { title: 'Error inesperado', status: 0 },
        ),
    });
  }

  protected alResolver(resolucion: Resolucion): void {
    this.resolucion.set(resolucion);
    this.caso.update((caso) => (caso ? { ...caso, estado: 'RESUELTO' } : caso));
  }
}

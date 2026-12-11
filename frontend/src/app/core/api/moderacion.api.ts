import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

/** Respuesta de GET /api/restricciones/autores/{autorId}/vigente en moderacion-service. */
export interface RestriccionVigente {
  readonly restringido: boolean;
  readonly motivo?: string | null;
  /** Instante ISO-8601 en que termina la restricción. */
  readonly fin?: string | null;
}

/** Un reporte tal como lo ve el moderador: el motivo y cuándo, nunca quién reportó. */
export interface ReporteDeCaso {
  readonly motivo: string;
  readonly reportadoEn: string;
}

/** Por qué una regla señaló el caso; inicio y fin son posiciones sobre el texto copiado. */
export interface EvidenciaDeCaso {
  readonly reglaId: string;
  readonly termino: string;
  readonly categoriaSenal?: string | null;
  readonly inicio: number;
  readonly fin: number;
}

/** Un caso pendiente de la cola (HU-15). El texto es la copia que llegó en el evento. */
export interface CasoPendiente {
  readonly id: number;
  readonly publicacionId: number;
  readonly autorId: string;
  readonly texto: string;
  /** Instante ISO-8601 en que se abrió el caso. */
  readonly creadoEn: string;
  readonly cantidadReportes: number;
  readonly reportes: readonly ReporteDeCaso[];
  readonly evidencias: readonly EvidenciaDeCaso[];
}

/** Un reporte en el detalle del caso: aquí sí viene quién reportó, porque solo lo ve el moderador. */
export interface ReporteDetalle extends ReporteDeCaso {
  readonly reportanteId: string;
}

/** Respuesta de GET /api/casos/{id} (HU-16): texto, motivos, quién reportó y términos marcados. */
export interface DetalleCaso {
  readonly id: number;
  readonly publicacionId: number;
  readonly autorId: string;
  readonly texto: string;
  readonly estado: 'PENDIENTE' | 'RESUELTO';
  /** Instante ISO-8601 en que se abrió el caso. */
  readonly creadoEn: string;
  readonly cantidadReportes: number;
  readonly reportes: readonly ReporteDetalle[];
  readonly evidencias: readonly EvidenciaDeCaso[];
}

/** Respuesta de GET /api/casos: una página de la cola y el total de pendientes. */
export interface ColaCasos {
  readonly elementos: readonly CasoPendiente[];
  readonly pagina: number;
  readonly tamano: number;
  readonly totalPendientes: number;
  readonly hayMas: boolean;
}

/** Decisiones con las que se resuelve un caso (HU-17, HU-18). HU-19 agrega la suya. */
export type DecisionCaso = 'SIN_ACCION' | 'OCULTAR_PUBLICACION';

/** Cuerpo de POST /api/casos/{id}/resolucion (HU-17). El moderador lo pone el backend desde el token. */
export interface ResolverCaso {
  readonly decision: DecisionCaso;
  readonly justificacion: string;
}

/** La decisión tal como quedó en el registro (HU-17, HU-20). */
export interface Resolucion {
  readonly casoId: number;
  readonly decision: DecisionCaso;
  readonly moderadorId: string;
  readonly justificacion: string;
  /** Instante ISO-8601 de la decisión. */
  readonly fecha: string;
}

/** Una fila del registro de decisiones (HU-20). */
export interface DecisionRegistrada extends Resolucion {
  readonly id: number;
  readonly publicacionId: number;
  readonly autorId: string;
}

/** Una página de GET /api/decisiones, de la más reciente a la más antigua. */
export interface RegistroDecisiones {
  readonly elementos: readonly DecisionRegistrada[];
  readonly pagina: number;
  readonly tamano: number;
  readonly total: number;
  readonly hayMas: boolean;
}

/** Conteo de casos agrupados por motivo de reporte (HU-24). */
export interface MotivoConteo {
  readonly motivo: string;
  readonly cantidad: number;
}

/** Respuesta de GET /api/resumen en moderacion-service (HU-24, RF-13). */
export interface ResumenModeracion {
  readonly totalCasos: number;
  readonly pendientes: number;
  readonly resueltos: number;
  readonly totalDecisiones: number;
  readonly tiempoPromedioResolucionMinutos: number;
  readonly porMotivo: readonly MotivoConteo[];
}

/**
 * Cliente de moderacion-service. El prefijo /api/moderacion lo resuelve el proxy (desarrollo)
 * o nginx (contenedor), que lo reescriben a /api en el puerto 8081.
 */
@Injectable({ providedIn: 'root' })
export class ModeracionApi {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/moderacion';

  restriccionVigente(autorId: string): Observable<RestriccionVigente> {
    return this.http.get<RestriccionVigente>(
      `${this.base}/restricciones/autores/${encodeURIComponent(autorId)}/vigente`,
    );
  }

  /** Casos pendientes del más antiguo al más reciente; solo el moderador (HU-15). */
  colaPendientes(pagina = 0, tamano?: number): Observable<ColaCasos> {
    let params = new HttpParams().set('pagina', pagina);
    if (tamano !== undefined) params = params.set('tamano', tamano);
    return this.http.get<ColaCasos>(`${this.base}/casos`, { params });
  }

  /** La evidencia completa de un caso; solo el moderador (HU-16). */
  detalleCaso(id: number): Observable<DetalleCaso> {
    return this.http.get<DetalleCaso>(`${this.base}/casos/${id}`);
  }

  /** Resuelve un caso con una decisión y su justificación; solo el moderador (HU-17). */
  resolverCaso(id: number, pedido: ResolverCaso): Observable<Resolucion> {
    return this.http.post<Resolucion>(`${this.base}/casos/${id}/resolucion`, pedido);
  }

  /** El registro de decisiones, de la más reciente a la más antigua; solo el moderador (HU-20). */
  registroDecisiones(pagina = 0, tamano?: number): Observable<RegistroDecisiones> {
    let params = new HttpParams().set('pagina', pagina);
    if (tamano !== undefined) params = params.set('tamano', tamano);
    return this.http.get<RegistroDecisiones>(`${this.base}/decisiones`, { params });
  }

  /** Resumen de carga de moderación; solo el moderador (HU-24). */
  resumen(): Observable<ResumenModeracion> {
    return this.http.get<ResumenModeracion>(`${this.base}/resumen`);
  }
}

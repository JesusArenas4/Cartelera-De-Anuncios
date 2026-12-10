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

/** Una regla de marcado (HU-23). El término llega normalizado: minúsculas y sin tildes. */
export interface ReglaMarcado {
  readonly id: string;
  readonly termino: string;
  readonly categoriaSenal: string;
  readonly activa: boolean;
}

/** Largos máximos que acepta POST /api/reglas (los de las columnas de la tabla). */
export const LARGO_MAXIMO_TERMINO = 100;
export const LARGO_MAXIMO_CATEGORIA = 30;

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

  /** Todas las reglas de marcado, activas e inactivas; solo el moderador (HU-23). */
  reglas(): Observable<ReglaMarcado[]> {
    return this.http.get<ReglaMarcado[]>(`${this.base}/reglas`);
  }

  /** Agrega una regla activa; responde 409 si ya hay una activa con ese término (HU-23). */
  agregarRegla(termino: string, categoriaSenal: string): Observable<ReglaMarcado> {
    return this.http.post<ReglaMarcado>(`${this.base}/reglas`, { termino, categoriaSenal });
  }

  /** Desactiva una regla; los casos ya creados conservan su evidencia (HU-23). */
  desactivarRegla(id: string): Observable<ReglaMarcado> {
    return this.http.post<ReglaMarcado>(
      `${this.base}/reglas/${encodeURIComponent(id)}/desactivacion`,
      null,
    );
  }
}

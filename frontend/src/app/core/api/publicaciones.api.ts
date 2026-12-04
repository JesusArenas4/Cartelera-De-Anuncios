import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

/** Una publicación en la lista de la cartelera (sin el cuerpo, que se ve en el detalle). */
export interface PublicacionResumen {
  readonly id: number;
  readonly titulo: string;
  readonly cuerpo?: string;
  readonly categoria: string;
  readonly autorId: string;
  /** Fecha y hora ISO-8601 de publicación. */
  readonly fechaCreacion: string;
}

/**
 * Una página por cursor. `siguienteCursor` es null en la última; si no, se devuelve tal cual
 * para pedir la siguiente. Es opaco: la interfaz no lo arma ni lo interpreta.
 */
export interface Pagina<T> {
  readonly elementos: readonly T[];
  readonly siguienteCursor: string | null;
}

export interface FiltroCartelera {
  readonly categoria?: string;
  readonly autorId?: string;
}

export const CATEGORIAS_PUBLICACION = [
  { valor: 'ACADEMICO', etiqueta: 'Académico' },
  { valor: 'EVENTOS', etiqueta: 'Eventos' },
  { valor: 'SERVICIOS', etiqueta: 'Servicios' },
  { valor: 'COMPRA_VENTA', etiqueta: 'Compra y venta' },
  { valor: 'GENERAL', etiqueta: 'General' },
] as const;

export type CategoriaPublicacion = (typeof CATEGORIAS_PUBLICACION)[number]['valor'];

export interface CrearPublicacionRequest {
  readonly titulo: string;
  readonly cuerpo: string;
  readonly categoria: CategoriaPublicacion;
}

export interface EditarPublicacionRequest {
  readonly titulo: string;
  readonly cuerpo: string;
  readonly categoria: CategoriaPublicacion;
}

/** Una publicación completa, como la devuelven el detalle (HU-11) y la creación (HU-01). */
export interface Publicacion {
  readonly id: number;
  readonly titulo: string;
  readonly cuerpo: string;
  readonly categoria: string;
  readonly autorId: string;
  readonly estado: string;
  readonly fechaCreacion: string;
}

export type PublicacionCreada = Publicacion;

/** Confirmación de POST /api/publicaciones/{id}/reportes. No trae quién reportó (RQ-01). */
export interface ReporteEnviado {
  readonly publicacionId: number;
  readonly estado: string;
}

/** Un comentario de una publicación (HU-12, HU-13). Un solo nivel. */
export interface Comentario {
  readonly id: number;
  readonly publicacionId: number;
  readonly autorId: string;
  readonly texto: string;
  readonly fechaCreacion: string;
}

/** Largo máximo de un comentario; el servicio rechaza uno más largo con 400. */
export const LARGO_MAXIMO_COMENTARIO = 1000;

/** Cliente de publicaciones-service (puerto 8080 vía proxy o nginx). */
@Injectable({ providedIn: 'root' })
export class PublicacionesApi {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/publicaciones';

  /** Una página de la cartelera; sin cursor, la primera (HU-04, HU-05). */
  listar(
    filtro: FiltroCartelera = {},
    cursor: string | null = null,
  ): Observable<Pagina<PublicacionResumen>> {
    let params = new HttpParams();
    if (filtro.categoria) params = params.set('categoria', filtro.categoria);
    if (filtro.autorId) params = params.set('autorId', filtro.autorId);
    if (cursor) params = params.set('cursor', cursor);
    return this.http.get<Pagina<PublicacionResumen>>(this.base, { params });
  }

  /** Detalle de una publicación visible; una oculta o inexistente responde 404 (HU-11). */
  detalle(id: number | string): Observable<Publicacion> {
    return this.http.get<Publicacion>(`${this.base}/${encodeURIComponent(id)}`);
  }

  /** Una página de comentarios, del más viejo al más nuevo; sin cursor, la primera (HU-13). */
  comentarios(publicacionId: number, cursor: string | null = null): Observable<Pagina<Comentario>> {
    let params = new HttpParams();
    if (cursor) params = params.set('cursor', cursor);
    return this.http.get<Pagina<Comentario>>(`${this.base}/${publicacionId}/comentarios`, { params });
  }

  /** Comenta una publicación visible; el autor lo pone el servicio a partir del token (HU-12). */
  comentar(publicacionId: number, texto: string): Observable<Comentario> {
    return this.http.post<Comentario>(`${this.base}/${publicacionId}/comentarios`, { texto });
  }

  crear(solicitud: CrearPublicacionRequest): Observable<PublicacionCreada> {
    return this.http.post<PublicacionCreada>(this.base, solicitud);
  }

  editar(id: string | number, solicitud: EditarPublicacionRequest): Observable<PublicacionCreada> {
    return this.http.put<PublicacionCreada>(`${this.base}/${id}`, solicitud);
  }

  /** Reporta una publicación ajena (HU-07). El reportante lo toma el backend del token, no se envía. */
  reportar(publicacionId: string | number, motivo: string): Observable<ReporteEnviado> {
    return this.http.post<ReporteEnviado>(
      `${this.base}/${encodeURIComponent(String(publicacionId))}/reportes`,
      { motivo },
    );
  }

  /** El autor borra su publicación: 204, o 403 si no es suya y 404 si ya no existe (HU-03). */
  eliminar(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }
}

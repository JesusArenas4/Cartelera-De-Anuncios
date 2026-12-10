import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export interface PublicacionResumen {
  readonly id: number;
  readonly titulo: string;
  readonly cuerpo?: string;
  readonly categoria: string;
  readonly autorId: string;
  readonly fechaCreacion: string;
}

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
  /** Solo cuando un moderador edita lo ajeno (HU-22). */
  readonly justificacion?: string;
}

export interface Publicacion {
  readonly id: number;
  readonly titulo: string;
  readonly cuerpo: string;
  readonly categoria: string;
  readonly autorId: string;
  readonly estado: string;
  readonly fechaCreacion: string;
  readonly imagenes?: readonly string[];
}

export type PublicacionCreada = Publicacion;

export interface ReporteEnviado {
  readonly publicacionId: number;
  readonly estado: string;
}

export interface Comentario {
  readonly id: number;
  readonly publicacionId: number;
  readonly autorId: string;
  readonly texto: string;
  readonly fechaCreacion: string;
}

export const LARGO_MAXIMO_COMENTARIO = 1000;
export const MAX_IMAGENES_PUBLICACION = 3;
export const TAMANO_MAXIMO_IMAGEN_BYTES = 5 * 1024 * 1024;

@Injectable({ providedIn: 'root' })
export class PublicacionesApi {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/publicaciones';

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

  detalle(id: number | string): Observable<Publicacion> {
    return this.http.get<Publicacion>(`${this.base}/${encodeURIComponent(id)}`);
  }

  /**
   * Una imagen de una publicación visible, por su posición (HU-10). Como blob y por HttpClient
   * para que viaje el token; una oculta, inexistente o sin esa imagen responde 404.
   */
  imagen(publicacionId: number, indice: number): Observable<Blob> {
    return this.http.get(`${this.base}/${publicacionId}/imagenes/${indice}`, {
      responseType: 'blob',
    });
  }

  comentarios(publicacionId: number, cursor: string | null = null): Observable<Pagina<Comentario>> {
    let params = new HttpParams();
    if (cursor) params = params.set('cursor', cursor);
    return this.http.get<Pagina<Comentario>>(`${this.base}/${publicacionId}/comentarios`, {
      params,
    });
  }

  comentar(publicacionId: number, texto: string): Observable<Comentario> {
    return this.http.post<Comentario>(`${this.base}/${publicacionId}/comentarios`, { texto });
  }

  crear(
    solicitud: CrearPublicacionRequest,
    imagenes: readonly File[] = [],
  ): Observable<PublicacionCreada> {
    if (imagenes.length === 0) {
      return this.http.post<PublicacionCreada>(this.base, solicitud);
    }

    const formData = new FormData();
    formData.append('titulo', solicitud.titulo);
    formData.append('cuerpo', solicitud.cuerpo);
    formData.append('categoria', solicitud.categoria);
    for (const imagen of imagenes) {
      formData.append('imagenes', imagen, imagen.name);
    }
    return this.http.post<PublicacionCreada>(this.base, formData);
  }

  editar(id: string | number, solicitud: EditarPublicacionRequest): Observable<PublicacionCreada> {
    return this.http.put<PublicacionCreada>(`${this.base}/${id}`, solicitud);
  }

  reportar(publicacionId: string | number, motivo: string): Observable<ReporteEnviado> {
    return this.http.post<ReporteEnviado>(
      `${this.base}/${encodeURIComponent(String(publicacionId))}/reportes`,
      { motivo },
    );
  }

  /** Con `justificacion` es un moderador borrando lo ajeno (HU-22); el dueño la omite. */
  eliminar(id: number, justificacion?: string): Observable<void> {
    return justificacion === undefined
      ? this.http.delete<void>(`${this.base}/${id}`)
      : this.http.delete<void>(`${this.base}/${id}`, { body: { justificacion } });
  }
}

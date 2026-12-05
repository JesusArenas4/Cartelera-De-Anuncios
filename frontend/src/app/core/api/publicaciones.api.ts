import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export interface PublicacionResumen {
  readonly id: string;
  readonly titulo: string;
  readonly cuerpo?: string;
  readonly categoria?: string;
  readonly autorId: string;
  /** Instante ISO-8601 de publicación. */
  readonly publicadaEn: string;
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

export interface PublicacionCreada {
  readonly id: number | string;
  readonly titulo: string;
  readonly cuerpo: string;
  readonly categoria: string;
  readonly autorId: string;
  readonly estado: string;
  readonly fechaCreacion: string;
}

/** Cliente de publicaciones-service (puerto 8080 vía proxy o nginx). */
@Injectable({ providedIn: 'root' })
export class PublicacionesApi {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/publicaciones';

  listar(filtro: FiltroCartelera = {}): Observable<PublicacionResumen[]> {
    let params = new HttpParams();
    if (filtro.categoria) params = params.set('categoria', filtro.categoria);
    if (filtro.autorId) params = params.set('autorId', filtro.autorId);
    return this.http.get<PublicacionResumen[]>(this.base, { params });
  }

  crear(solicitud: CrearPublicacionRequest): Observable<PublicacionCreada> {
    return this.http.post<PublicacionCreada>(this.base, solicitud);
  }

  editar(id: string | number, solicitud: EditarPublicacionRequest): Observable<PublicacionCreada> {
    return this.http.put<PublicacionCreada>(`${this.base}/${id}`, solicitud);
  }
}
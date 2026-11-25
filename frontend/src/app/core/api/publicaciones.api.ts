import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

/**
 * Resumen de una publicación visible en la cartelera.
 *
 * PROVISIONAL: publicaciones-service todavía no expone este endpoint. Los campos se ajustan
 * al contrato real cuando lo publique la historia que implementa el listado.
 */
export interface PublicacionResumen {
  readonly id: string;
  readonly titulo: string;
  readonly autorId: string;
  /** Instante ISO-8601 de publicación. */
  readonly publicadaEn: string;
}

/** Filtros combinables de la cartelera. Un campo ausente no filtra. */
export interface FiltroCartelera {
  readonly categoria?: string;
  readonly autorId?: string;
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
}

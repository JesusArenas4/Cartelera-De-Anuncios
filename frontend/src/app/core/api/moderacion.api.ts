import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

/** Respuesta de GET /api/restricciones/autores/{autorId}/vigente en moderacion-service. */
export interface RestriccionVigente {
  readonly restringido: boolean;
  readonly motivo?: string | null;
  /** Instante ISO-8601 en que termina la restricción. */
  readonly fin?: string | null;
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
}

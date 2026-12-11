import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { ModeracionApi } from './moderacion.api';

describe('ModeracionApi', () => {
  it('consulta la restricción vigente con el autor codificado en la ruta', async () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const api = TestBed.inject(ModeracionApi);
    const backend = TestBed.inject(HttpTestingController);

    const respuesta = firstValueFrom(api.restriccionVigente('autor/1'));
    const peticion = backend.expectOne('/api/moderacion/restricciones/autores/autor%2F1/vigente');
    expect(peticion.request.method).toBe('GET');
    peticion.flush({ restringido: false });

    expect(await respuesta).toEqual({ restringido: false });
    backend.verify();
  });

  it('pide la cola de casos pendientes con la página indicada', async () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const api = TestBed.inject(ModeracionApi);
    const backend = TestBed.inject(HttpTestingController);

    const respuesta = firstValueFrom(api.colaPendientes(2, 10));
    const peticion = backend.expectOne('/api/moderacion/casos?pagina=2&tamano=10');
    expect(peticion.request.method).toBe('GET');
    const cola = { elementos: [], pagina: 2, tamano: 10, totalPendientes: 0, hayMas: false };
    peticion.flush(cola);

    expect(await respuesta).toEqual(cola);
    backend.verify();
  });

  it('pide el detalle de un caso por su id', async () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const api = TestBed.inject(ModeracionApi);
    const backend = TestBed.inject(HttpTestingController);

    const respuesta = firstValueFrom(api.detalleCaso(7));
    const peticion = backend.expectOne('/api/moderacion/casos/7');
    expect(peticion.request.method).toBe('GET');
    peticion.flush({ id: 7 });

    expect(await respuesta).toEqual({ id: 7 });
    backend.verify();
  });

  it('resuelve un caso con POST y solo la decisión y la justificación', async () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const api = TestBed.inject(ModeracionApi);
    const backend = TestBed.inject(HttpTestingController);

    const respuesta = firstValueFrom(
      api.resolverCaso(7, { decision: 'SIN_ACCION', justificacion: 'Uso literal' }),
    );
    const peticion = backend.expectOne('/api/moderacion/casos/7/resolucion');
    expect(peticion.request.method).toBe('POST');
    expect(peticion.request.body).toEqual({ decision: 'SIN_ACCION', justificacion: 'Uso literal' });
    peticion.flush({
      casoId: 7,
      decision: 'SIN_ACCION',
      moderadorId: 'mod-1',
      justificacion: 'Uso literal',
      fecha: 'x',
    });

    expect((await respuesta).moderadorId).toBe('mod-1');
    backend.verify();
  });
});

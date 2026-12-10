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

  it('lista las reglas de marcado', async () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const api = TestBed.inject(ModeracionApi);
    const backend = TestBed.inject(HttpTestingController);

    const respuesta = firstValueFrom(api.reglas());
    const peticion = backend.expectOne('/api/moderacion/reglas');
    expect(peticion.request.method).toBe('GET');
    const reglas = [{ id: 'R-001', termino: 'estafa', categoriaSenal: 'fraude', activa: true }];
    peticion.flush(reglas);

    expect(await respuesta).toEqual(reglas);
    backend.verify();
  });

  it('agrega una regla con su término y categoría', async () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const api = TestBed.inject(ModeracionApi);
    const backend = TestBed.inject(HttpTestingController);

    const respuesta = firstValueFrom(api.agregarRegla('ganga', 'spam'));
    const peticion = backend.expectOne('/api/moderacion/reglas');
    expect(peticion.request.method).toBe('POST');
    expect(peticion.request.body).toEqual({ termino: 'ganga', categoriaSenal: 'spam' });
    const creada = { id: 'R-1A2B3C4D', termino: 'ganga', categoriaSenal: 'spam', activa: true };
    peticion.flush(creada);

    expect(await respuesta).toEqual(creada);
    backend.verify();
  });

  it('desactiva una regla con el id codificado en la ruta', async () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const api = TestBed.inject(ModeracionApi);
    const backend = TestBed.inject(HttpTestingController);

    const respuesta = firstValueFrom(api.desactivarRegla('R/1'));
    const peticion = backend.expectOne('/api/moderacion/reglas/R%2F1/desactivacion');
    expect(peticion.request.method).toBe('POST');
    peticion.flush({ id: 'R/1', termino: 'x', categoriaSenal: 'spam', activa: false });

    expect((await respuesta).activa).toBe(false);
    backend.verify();
  });
});

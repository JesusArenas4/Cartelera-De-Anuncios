import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';
import { ModeracionApi, ResumenModeracion } from '../../core/api/moderacion.api';
import { ErrorApi } from '../../core/api/problema-api';
import { ResumenModeracionPage } from './resumen-moderacion.page';

describe('ResumenModeracionPage', () => {
  const crear = (respuesta: ReturnType<ModeracionApi['resumen']>) => {
    const api = { resumen: vi.fn(() => respuesta) };
    TestBed.configureTestingModule({
      imports: [ResumenModeracionPage],
      providers: [provideRouter([]), { provide: ModeracionApi, useValue: api }],
    });
    const fixture = TestBed.createComponent(ResumenModeracionPage);
    fixture.detectChanges();
    return fixture;
  };

  it('muestra las tarjetas y las barras por motivo', () => {
    const datos: ResumenModeracion = {
      totalCasos: 5,
      pendientes: 2,
      resueltos: 3,
      totalDecisiones: 3,
      tiempoPromedioResolucionMinutos: 42.5,
      porMotivo: [
        { motivo: 'Spam', cantidad: 4 },
        { motivo: 'Fraude', cantidad: 1 },
      ],
    };

    const fixture = crear(of(datos));
    const texto = fixture.nativeElement.textContent as string;

    expect(texto).toContain('5');
    expect(texto).toContain('42.5 min');
    expect(texto).toContain('Spam');
    expect(texto).toContain('Fraude');
  });

  it('muestra ceros y mensaje vacío cuando no hay casos', () => {
    const vacio: ResumenModeracion = {
      totalCasos: 0,
      pendientes: 0,
      resueltos: 0,
      totalDecisiones: 0,
      tiempoPromedioResolucionMinutos: 0,
      porMotivo: [],
    };

    const fixture = crear(of(vacio));
    const texto = fixture.nativeElement.textContent as string;

    expect(texto).toContain('0 min');
    expect(texto).toContain('No hay casos con motivos registrados.');
  });

  it('muestra el error si el backend falla', () => {
    const fixture = crear(throwError(() => new ErrorApi({ status: 403, detail: 'Solo moderadores' })));
    const alerta = fixture.nativeElement.querySelector('[role="alert"]');

    expect(alerta?.textContent).toContain('Solo moderadores');
  });
});
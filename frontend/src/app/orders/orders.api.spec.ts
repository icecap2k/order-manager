import { HttpErrorResponse, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { OrdersApi, problemMessage } from './orders.api';

describe('OrdersApi', () => {
  let api: OrdersApi;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    api = TestBed.inject(OrdersApi);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('lists orders with GET /orders', () => {
    api.list().subscribe();
    expect(http.expectOne('/orders').request.method).toBe('GET');
  });

  it('creates an order posting the currency', () => {
    api.create('EUR').subscribe();
    const req = http.expectOne('/orders');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ currency: 'EUR' });
  });

  it('adds a line posting the body the Java API expects', () => {
    const line = { productId: 'sku', quantity: 2, unitPrice: 9.5, currency: 'EUR' };
    api.addLine('abc', line).subscribe();
    const req = http.expectOne('/orders/abc/lines');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(line);
  });

  it('confirms, cancels and asks the risk of an order', () => {
    api.confirm('abc').subscribe();
    expect(http.expectOne('/orders/abc/confirm').request.method).toBe('POST');
    api.cancel('abc').subscribe();
    expect(http.expectOne('/orders/abc/cancel').request.method).toBe('POST');
    api.risk('abc').subscribe();
    expect(http.expectOne('/orders/abc/risk').request.method).toBe('GET');
  });
});

describe('problemMessage', () => {
  const fail = (status: number, error: unknown) => new HttpErrorResponse({ status, error });

  it('uses the detail of a ProblemDetail', () => {
    expect(problemMessage(fail(409, { detail: 'cannot confirm an empty order' }))).toBe('cannot confirm an empty order');
  });

  it('joins field errors of a validation problem', () => {
    expect(problemMessage(fail(400, { errors: { currency: 'bad', quantity: 'low' } }))).toBe(
      'currency: bad; quantity: low',
    );
  });

  it('explains when the API is unreachable', () => {
    expect(problemMessage(fail(0, null))).toBe('No se pudo conectar con la API.');
  });

  it('falls back to a generic message', () => {
    expect(problemMessage(new Error('boom'))).toBe('Error inesperado.');
  });
});

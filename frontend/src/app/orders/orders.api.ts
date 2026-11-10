import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { AddLineRequest, Order, Risk } from './order.model';

/** Único sitio que conoce las URLs de la API. Los componentes no usan HttpClient directamente. */
@Injectable({ providedIn: 'root' })
export class OrdersApi {
  private readonly http = inject(HttpClient);

  list(): Observable<Order[]> {
    return this.http.get<Order[]>('/orders');
  }

  get(id: string): Observable<Order> {
    return this.http.get<Order>(`/orders/${id}`);
  }

  create(currency: string): Observable<Order> {
    return this.http.post<Order>('/orders', { currency });
  }

  addLine(id: string, line: AddLineRequest): Observable<Order> {
    return this.http.post<Order>(`/orders/${id}/lines`, line);
  }

  confirm(id: string): Observable<Order> {
    return this.http.post<Order>(`/orders/${id}/confirm`, null);
  }

  cancel(id: string): Observable<Order> {
    return this.http.post<Order>(`/orders/${id}/cancel`, null);
  }

  risk(id: string): Observable<Risk> {
    return this.http.get<Risk>(`/orders/${id}/risk`);
  }
}

/** Convierte un error HTTP en un texto para el usuario, aprovechando el ProblemDetail del backend. */
export function problemMessage(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    if (error.status === 0) {
      return 'No se pudo conectar con la API.';
    }
    const problem = error.error as { detail?: string; errors?: Record<string, string> } | null;
    if (problem?.errors) {
      return Object.entries(problem.errors)
        .map(([field, message]) => `${field}: ${message}`)
        .join('; ');
    }
    if (problem?.detail) {
      return problem.detail;
    }
  }
  return 'Error inesperado.';
}

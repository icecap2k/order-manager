import { DecimalPipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { Observable } from 'rxjs';
import { Order, Risk } from './order.model';
import { OrdersApi, problemMessage } from './orders.api';

@Component({
  selector: 'app-order-detail',
  imports: [ReactiveFormsModule, RouterLink, DecimalPipe],
  template: `
    <p><a routerLink="/">← Volver a la lista</a></p>

    @if (error(); as message) {
      <p class="error" role="alert">{{ message }}</p>
    }

    @if (order(); as o) {
      <h2>Pedido {{ o.id.slice(0, 8) }} <span class="badge" [class]="o.status">{{ o.status }}</span></h2>

      <table>
        <thead>
          <tr><th>Producto</th><th>Cantidad</th><th>Precio</th><th>Subtotal</th></tr>
        </thead>
        <tbody>
          @for (line of o.lines; track line.productId) {
            <tr>
              <td>{{ line.productId }}</td>
              <td>{{ line.quantity }}</td>
              <td>{{ line.unitPrice.amount | number: '1.2-2' }}</td>
              <td>{{ line.subtotal.amount | number: '1.2-2' }}</td>
            </tr>
          } @empty {
            <tr><td colspan="4" class="muted">Sin líneas.</td></tr>
          }
        </tbody>
        <tfoot>
          <tr><th colspan="3">Total</th><th>{{ o.total.amount | number: '1.2-2' }} {{ o.total.currency }}</th></tr>
        </tfoot>
      </table>

      @if (canEdit()) {
        <h3>Añadir línea</h3>
        <form [formGroup]="lineForm" (ngSubmit)="addLine()" class="inline-form">
          <label>Producto <input formControlName="productId" /></label>
          <label>Cantidad <input type="number" formControlName="quantity" /></label>
          <label>Precio <input type="number" step="0.01" formControlName="unitPrice" /></label>
          <button type="submit" [disabled]="lineForm.invalid">Añadir</button>
        </form>
      }

      <div class="actions">
        @if (canEdit()) {
          <button (click)="confirm()" [disabled]="o.lines.length === 0">Confirmar</button>
        }
        @if (canCancel()) {
          <button (click)="cancel()" class="danger">Cancelar</button>
        }
        <button (click)="loadRisk()">Evaluar riesgo</button>
      </div>

      @if (risk(); as r) {
        <p class="risk" [class]="r.level">
          Riesgo <strong>{{ r.level }}</strong> ({{ r.score }} puntos)
          @if (r.reasons.length > 0) { — {{ r.reasons.join(', ') }} }
        </p>
      }
    }
  `,
})
export class OrderDetail implements OnInit {
  private readonly api = inject(OrdersApi);
  private readonly id = inject(ActivatedRoute).snapshot.paramMap.get('id')!;

  protected readonly order = signal<Order | null>(null);
  protected readonly risk = signal<Risk | null>(null);
  protected readonly error = signal<string | null>(null);

  protected readonly canEdit = computed(() => this.order()?.status === 'CREATED');
  protected readonly canCancel = computed(() => ['CREATED', 'CONFIRMED'].includes(this.order()?.status ?? ''));

  protected readonly lineForm = inject(FormBuilder).nonNullable.group({
    productId: ['', Validators.required],
    quantity: [1, [Validators.required, Validators.min(1)]],
    unitPrice: [0, [Validators.required, Validators.min(0)]],
  });

  ngOnInit(): void {
    this.apply(this.api.get(this.id));
  }

  protected addLine(): void {
    const current = this.order();
    if (this.lineForm.invalid || !current) {
      return;
    }
    this.apply(this.api.addLine(this.id, { ...this.lineForm.getRawValue(), currency: current.currency }));
    this.lineForm.reset();
  }

  protected confirm(): void {
    this.apply(this.api.confirm(this.id));
  }

  protected cancel(): void {
    this.apply(this.api.cancel(this.id));
  }

  protected loadRisk(): void {
    this.api.risk(this.id).subscribe({
      next: (risk) => {
        this.risk.set(risk);
        this.error.set(null);
      },
      error: (err) => this.error.set(problemMessage(err)),
    });
  }

  /** Cada acción devuelve el pedido actualizado: lo guardamos y limpiamos el error anterior. */
  private apply(request: Observable<Order>): void {
    request.subscribe({
      next: (order) => {
        this.order.set(order);
        this.error.set(null);
        this.risk.set(null);
      },
      error: (err) => this.error.set(problemMessage(err)),
    });
  }
}

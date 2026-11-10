import { DecimalPipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { Order } from './order.model';
import { OrdersApi, problemMessage } from './orders.api';

@Component({
  selector: 'app-order-list',
  imports: [ReactiveFormsModule, RouterLink, DecimalPipe],
  template: `
    <h2>Pedidos</h2>

    <form [formGroup]="form" (ngSubmit)="create()" class="inline-form">
      <label>
        Moneda
        <input formControlName="currency" maxlength="3" placeholder="EUR" />
      </label>
      <button type="submit" [disabled]="form.invalid">Crear pedido</button>
    </form>

    @if (error(); as message) {
      <p class="error" role="alert">{{ message }}</p>
    }

    @if (orders().length === 0) {
      <p class="muted">No hay pedidos todavía.</p>
    } @else {
      <table>
        <thead>
          <tr><th>Id</th><th>Estado</th><th>Líneas</th><th>Total</th></tr>
        </thead>
        <tbody>
          @for (order of orders(); track order.id) {
            <tr>
              <td><a [routerLink]="['/orders', order.id]">{{ order.id.slice(0, 8) }}</a></td>
              <td><span class="badge" [class]="order.status">{{ order.status }}</span></td>
              <td>{{ order.lines.length }}</td>
              <td>{{ order.total.amount | number: '1.2-2' }} {{ order.total.currency }}</td>
            </tr>
          }
        </tbody>
      </table>
    }
  `,
})
export class OrderList implements OnInit {
  private readonly api = inject(OrdersApi);
  private readonly router = inject(Router);

  protected readonly orders = signal<Order[]>([]);
  protected readonly error = signal<string | null>(null);

  protected readonly form = inject(FormBuilder).nonNullable.group({
    currency: ['EUR', [Validators.required, Validators.pattern(/^[A-Z]{3}$/)]],
  });

  ngOnInit(): void {
    this.api.list().subscribe({
      next: (orders) => this.orders.set(orders),
      error: (err) => this.error.set(problemMessage(err)),
    });
  }

  protected create(): void {
    if (this.form.invalid) {
      return;
    }
    this.api.create(this.form.getRawValue().currency).subscribe({
      next: (order) => this.router.navigate(['/orders', order.id]),
      error: (err) => this.error.set(problemMessage(err)),
    });
  }
}

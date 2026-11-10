import { Routes } from '@angular/router';
import { OrderDetail } from './orders/order-detail';
import { OrderList } from './orders/order-list';

export const routes: Routes = [
  { path: '', component: OrderList },
  { path: 'orders/:id', component: OrderDetail },
  { path: '**', redirectTo: '' },
];

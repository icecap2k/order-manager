import { Component } from '@angular/core';
import { RouterLink, RouterOutlet } from '@angular/router';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink],
  template: `
    <header><a routerLink="/"><h1>Order Manager</h1></a></header>
    <main><router-outlet /></main>
  `,
})
export class App {}

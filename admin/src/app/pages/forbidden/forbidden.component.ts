import { Component } from '@angular/core';

@Component({
  selector: 'app-forbidden',
  standalone: true,
  template: `
    <div class="ufq-card">
      <h1>Ruxsat yoʻq</h1>
      <p class="subtitle">Sizning rolingiz bu boʻlimni ochishga ruxsat bermaydi. Kerak boʻlsa, Super Admin'ga murojaat qiling.</p>
    </div>
  `
})
export class ForbiddenComponent {}
